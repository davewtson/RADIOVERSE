package com.radioverse.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.selects.onAwait
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.net.InetAddress
import java.io.IOException
import java.util.concurrent.TimeUnit

class RadioBrowserApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .build()

    // Discover mirror hostnames through Radio Browser's /json/servers endpoint.
    // DNS reverse lookups are unreliable on some Android networks, so do not
    // treat an IP address's canonicalHostName as a guaranteed mirror name.
    private val bootstrapServers = listOf(
        "de1.api.radio-browser.info",
        "nl1.api.radio-browser.info",
        "at1.api.radio-browser.info"
    )

    @Volatile
    private var cachedServers: List<String>? = null
    @Volatile
    private var preferredServer: String? = null

    private suspend fun discoverServers(): List<String> {
        cachedServers?.let { return it }
        val discovered = coroutineScope {
            val attempts = bootstrapServers.map { bootstrap ->
                async(Dispatchers.IO) {
                    runCatching {
                        val request = Request.Builder()
                            .url("https://$bootstrap/json/servers")
                            .header("User-Agent", "RADIOVERSE/1.0")
                            .build()
                        client.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) throw IOException("Mirror discovery failed (\${response.code})")
                            val array = JSONArray(response.body?.string().orEmpty())
                            buildList {
                                for (i in 0 until array.length()) {
                                    val name = array.getJSONObject(i).optString("name").lowercase()
                                    if (name.matches(Regex("[a-z0-9-]+\\.api\\.radio-browser\\.info"))) add(name)
                                }
                            }
                        }
                    }
                }
            }
            val pending = attempts.toMutableList()
            var found = emptyList<String>()
            while (pending.isNotEmpty() && found.isEmpty()) {
                val (finished, result) = select<Pair<kotlinx.coroutines.Deferred<Result<List<String>>>, Result<List<String>>>> {
                    pending.forEach { task -> task.onAwait { task to it } }
                }
                pending.remove(finished)
                found = result.getOrNull().orEmpty()
            }
            attempts.forEach { it.cancel() }
            found
        }
        val result = (discovered.distinct() + bootstrapServers).distinct()
        cachedServers = result
        return result
    }

    private suspend fun getArray(path: String): JSONArray = coroutineScope {
        val servers = discoverServers()
        val ordered = listOfNotNull(preferredServer) + servers.filterNot { it == preferredServer }
        val attempts = ordered.map { server ->
            async(Dispatchers.IO) {
                server to runCatching {
                    val request = Request.Builder()
                        .url("https://$server/json/$path")
                        .header("User-Agent", "RADIOVERSE/1.0")
                        .build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) throw IOException("HTTP \${response.code}")
                        JSONArray(response.body?.string().orEmpty())
                    }
                }
            }
        }
        val pending = attempts.toMutableList()
        var lastFailure: Throwable? = null
        while (pending.isNotEmpty()) {
            val (finished, result) = select<Pair<kotlinx.coroutines.Deferred<Pair<String, Result<JSONArray>>>, Pair<String, Result<JSONArray>>>> {
                pending.forEach { task -> task.onAwait { task to it } }
            }
            pending.remove(finished)
            val (server, response) = result
            if (response.isSuccess) {
                preferredServer = server
                attempts.filterNot { it === finished }.forEach { it.cancel() }
                return@coroutineScope response.getOrThrow()
            }
            lastFailure = response.exceptionOrNull()
        }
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
            "stations/topclick/80"
        } else {
            "stations/search?name=${URLEncoder.encode(query, "UTF-8")}&limit=80&hidebroken=true&order=clickcount&reverse=true"
        }
        return stationsFrom(getArray(path))
    }


    suspend fun loadArtistStations(artist: String): List<RadioStation> {
        val term = artist.trim()
        if (term.isBlank()) return emptyList()
        val encoded = URLEncoder.encode(term, "UTF-8")
        val matches = stationsFrom(getArray(
            "stations/search?name=$encoded&limit=100&hidebroken=true&order=clickcount&reverse=true"
        ))
        return matches
            .filter { it.name.contains(term, ignoreCase = true) }
            .distinctBy { it.id }
            .sortedWith(
                compareBy<RadioStation> {
                    if (it.name.equals(term, ignoreCase = true)) 0
                    else if (it.name.startsWith(term, ignoreCase = true)) 1
                    else 2
                }.thenByDescending { it.bitrate }
            )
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
