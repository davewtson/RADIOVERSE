package com.radioverse.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.ConcurrentHashMap

class RadioBrowserApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .build()

    // Use Radio Browser's all-host DNS endpoint, which routes to currently
    // available infrastructure, plus the documented primary mirror as fallback.
    // Avoid retired/stale mirror names that can return 503 or fail DNS.
    private val bootstrapServers = listOf(
        "all.api.radio-browser.info",
        "de1.api.radio-browser.info"
    )

    @Volatile
    private var preferredServer: String? = null
    private val responseCache = ConcurrentHashMap<String, Pair<Long, String>>()
    private val cacheFreshMs = 5 * 60 * 1000L

    private suspend fun getArray(path: String): JSONArray = coroutineScope {
        val now = System.currentTimeMillis()
        val cached = responseCache[path]
        if (cached != null && now - cached.first < cacheFreshMs) {
            return@coroutineScope JSONArray(cached.second)
        }

        // Try the last known fast mirror first; otherwise start with the
        // original endpoint. Remaining mirrors are fallbacks in parallel.
        val ordered = (listOfNotNull(preferredServer) + bootstrapServers.filterNot { it == preferredServer }).distinct()
        val results = Channel<Pair<String, Result<String>>>(Channel.UNLIMITED)
        val attempts = ordered.map { server ->
            async(Dispatchers.IO) {
                val result = runCatching {
                    val request = Request.Builder()
                        .url("https://$server/json/$path")
                        .header("User-Agent", "RADIOVERSE/1.0")
                        .build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                        val body = response.body?.string() ?: throw IOException("Empty directory response")
                        // Validate inside each mirror attempt so a malformed
                        // HTTP 200 response cannot beat a healthy mirror.
                        JSONArray(body)
                        body
                    }
                }
                results.send(server to result)
            }
        }

        var lastFailure: Throwable? = null
        repeat(attempts.size) {
            val (server, result) = results.receive()
            if (result.isSuccess) {
                val body = result.getOrThrow()
                preferredServer = server
                responseCache[path] = System.currentTimeMillis() to body
                attempts.forEach { it.cancel() }
                results.close()
                return@coroutineScope JSONArray(body)
            }
            lastFailure = result.exceptionOrNull()
        }
        results.close()

        // If every mirror is unavailable, use this exact query's stale result
        // rather than showing an unrelated station list or a blank directory.
        if (cached != null) return@coroutineScope JSONArray(cached.second)
        throw IOException(lastFailure?.message ?: "Radio directory temporarily unavailable")
    }

    private fun stationsFrom(array: JSONArray): List<RadioStation> = buildList {
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val resolved = item.optString("url_resolved")
            val original = item.optString("url")
            val streams = listOf(resolved, original)
                .filter { it.startsWith("http://") || it.startsWith("https://") }
                .distinct()
            if (streams.isNotEmpty()) {
                add(
                    RadioStation(
                        item.optString("stationuuid"),
                        item.optString("name", "Unknown station"),
                        item.optString("country"),
                        item.optString("tags"),
                        streams.first(),
                        streams,
                        item.optString("favicon"),
                        item.optInt("bitrate"),
                        item.optString("codec"),
                        item.optInt("lastcheckok") == 1,
                        item.optString("lastcheckoktime_iso8601"),
                        item.optDouble("geo_lat").takeIf { !item.isNull("geo_lat") },
                        item.optDouble("geo_long").takeIf { !item.isNull("geo_long") },
                        item.optDouble("geo_distance").takeIf { !item.isNull("geo_distance") },
                        item.optString("homepage")
                    )
                )
            }
        }
    }

    suspend fun load(query: String = ""): List<RadioStation> {
        val path = if (query.isBlank()) {
            "stations/topclick/80?limit=80&hidebroken=true&order=clickcount&reverse=true"
        } else {
            "stations/search?name=${URLEncoder.encode(query, "UTF-8")}&limit=80&hidebroken=true&order=clickcount&reverse=true"
        }
        return stationsFrom(getArray(path))
    }


    suspend fun loadArtistStations(artist: String): List<RadioStation> {
        val term = artist.trim()
        if (term.isBlank()) return emptyList()
        val encoded = URLEncoder.encode(term, "UTF-8")

        // Start with exact artist-name matches. For Ennio Morricone, also
        // include verified-live film/soundtrack stations because many stations
        // play his scores without putting his name in the station title.
        val direct = stationsFrom(getArray(
            "stations/search?name=$encoded&limit=100&hidebroken=true&order=clickcount&reverse=true"
        )).filter {
            it.name.contains(term, ignoreCase = true) &&
                it.lastCheckOk &&
                it.streamUrl.isNotBlank()
        }

        val soundtrackStations = if (term.equals("Ennio Morricone", ignoreCase = true)) {
            val tags = listOf("soundtrack", "soundtracks", "film music", "movie soundtracks", "film score", "cinema")
            coroutineScope {
                tags.map { tag ->
                    async(Dispatchers.IO) {
                        runCatching {
                            val tagValue = URLEncoder.encode(tag, "UTF-8")
                            stationsFrom(getArray(
                                "stations/search?tag=$tagValue&limit=40&hidebroken=true&order=clickcount&reverse=true"
                            )).filter { it.lastCheckOk && it.streamUrl.isNotBlank() }
                        }.getOrDefault(emptyList())
                    }
                }.flatMap { it.await() }
            }
        } else {
            emptyList()
        }

        val candidates = (direct + soundtrackStations)
            .distinctBy { it.streamUrl.trim().lowercase() }
            .sortedWith(
                compareBy<RadioStation> {
                    when {
                        it.name.equals(term, ignoreCase = true) -> 0
                        it.name.contains(term, ignoreCase = true) -> 1
                        else -> 2
                    }
                }.thenByDescending { it.bitrate }
            )
            .take(if (term.equals("Ennio Morricone", ignoreCase = true)) 24 else 12)

        // Probe candidate streams before displaying them. Keep more options
        // for Morricone because soundtrack stations often rotate availability.
        val maxResults = if (term.equals("Ennio Morricone", ignoreCase = true)) 10 else 3
        return coroutineScope {
            val checks = candidates.map { station ->
                async(Dispatchers.IO) {
                    runCatching {
                        val request = Request.Builder()
                            .url(station.streamUrl)
                            .header("Range", "bytes=0-1")
                            .header("User-Agent", "RADIOVERSE/1.0")
                            .build()
                        client.newCall(request).execute().use { response ->
                            response.isSuccessful &&
                                (response.body?.byteStream()?.read() ?: -1) >= 0
                        }
                    }.getOrDefault(false)
                }
            }
            candidates.zip(checks.map { it.await() })
                .filter { it.second }
                .map { it.first }
                .take(maxResults)
        }
    }

    suspend fun loadNearby(latitude: Double, longitude: Double, radiusKm: Int = 50): List<RadioStation> {
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0)
        val path = "stations/search?geo_lat=" + latitude + "&geo_long=" + longitude + "&geo_distance=" + (radiusKm * 1000) + "&has_geo_info=true&limit=200&hidebroken=true"
        return stationsFrom(getArray(path)).sortedBy { it.geoDistanceMeters ?: Double.MAX_VALUE }
    }

    suspend fun loadByTag(tag: String): List<RadioStation> {
        val encoded = URLEncoder.encode(tag, "UTF-8").replace("+", "%20")
        return stationsFrom(getArray("stations/bytag/$encoded?limit=80&hidebroken=true&order=clickcount&reverse=true"))
    }

    suspend fun loadByCountryCode(code: String): List<RadioStation> {
        val safeCode = URLEncoder.encode(code, "UTF-8")
        val stations = stationsFrom(getArray("stations/bycountrycodeexact/$safeCode?limit=500&hidebroken=true&order=clickcount&reverse=true"))
        if (!code.equals("ie", ignoreCase = true)) return stations

        val featured = listOf(
            "q102", "radio nova", "east coast fm", "98fm", "fm104", "spin 1038",
            "sunshine 106.8", "today fm", "newstalk", "rte radio 1", "rte 2fm",
            "rte lyric", "rte gold", "rte pulse", "rte 2xm", "raidio na gaeltachta",
            "raidio na life", "classic hits", "christmas fm", "dublin city fm",
            "highland radio", "iradio", "ocean fm", "galway bay fm", "midwest radio",
            "radio kerry", "beat 102", "wlr", "south east radio", "kfm", "kclr",
            "lmfm", "midlands 103", "clare fm", "live 95", "tipp fm", "red fm",
            "cork 96", "c103", "shannonside", "northern sound"
        )
        fun priority(station: RadioStation): Int {
            val name = station.name.lowercase()
            return featured.indexOfFirst { name.contains(it) }.let { if (it < 0) Int.MAX_VALUE else it }
        }
        return stations.sortedWith(compareBy<RadioStation> { priority(it) }.thenByDescending { it.name })
    }

    suspend fun loadByCountry(country: String): List<RadioStation> {
        val encoded = URLEncoder.encode(country, "UTF-8").replace("+", "%20")
        return stationsFrom(getArray("stations/bycountry/$encoded?limit=80&hidebroken=true&order=clickcount&reverse=true"))
    }

    suspend fun popularTags(): List<String> = withContext(Dispatchers.IO) {
        val array = getArray("tags?order=stationcount&reverse=true&limit=100")
        buildList {
            for (i in 0 until array.length()) {
                val tag = array.getJSONObject(i).optString("name")
                if (tag.isNotBlank()) add(tag)
            }
        }
    }

    suspend fun popularCountries(): List<String> = withContext(Dispatchers.IO) {
        val array = getArray("countries?order=stationcount&reverse=true&limit=100")
        buildList {
            for (i in 0 until array.length()) {
                val country = array.getJSONObject(i).optString("name")
                if (country.isNotBlank()) add(country)
            }
        }
    }
}
