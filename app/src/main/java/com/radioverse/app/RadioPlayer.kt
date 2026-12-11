package com.radioverse.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.net.Uri
import android.text.Html
import androidx.media3.common.AudioAttributes
import androidx.media3.common.Metadata
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.LibraryResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.google.common.collect.ImmutableList
import org.json.JSONArray
import androidx.media3.session.SessionToken
import java.util.concurrent.Executor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

@UnstableApi
class RadioPlaybackService : MediaLibraryService() {
    companion object {
        @Volatile
        var trackInfoListener: ((String, String, String) -> Unit)? = null

        private fun parseIcyTitle(rawTitle: String): Triple<String, String, String> {
            val value = rawTitle.trim()
            val artist = if (value.contains(" - ")) value.substringBefore(" - ").trim() else ""
            val title = if (value.contains(" - ")) value.substringAfter(" - ").trim() else value
            val year = Regex("""\b(?:19|20)\d{2}\b""").find(value)?.value.orEmpty()
            return Triple(artist, title, year)
        }
    }

    private lateinit var player: ExoPlayer
    private lateinit var mediaSession: MediaLibrarySession
    private val browserApi = RadioBrowserApi()
    private val libraryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stationCache = java.util.concurrent.ConcurrentHashMap<String, RadioStation>()

    private fun folder(id: String, title: String): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false).build())
        .build()

    private fun stationItem(station: RadioStation): MediaItem {
        stationCache[station.id] = station
        val metadata = MediaMetadata.Builder().setTitle(station.name).setArtist(station.country)
            .setArtworkUri(station.favicon.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let(Uri::parse))
            .setIsBrowsable(false).setIsPlayable(true).build()
        return MediaItem.Builder().setMediaId(station.id).setUri(station.streamUrl).setMediaMetadata(metadata).build()
    }

    private fun savedStations(key: String): List<RadioStation> = try {
        val raw = getSharedPreferences("radioverse_library", Context.MODE_PRIVATE).getString(key, "[]")
        val array = JSONArray(raw ?: "[]")
        buildList {
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val urls = o.optJSONArray("streamUrls") ?: JSONArray().put(o.optString("streamUrl"))
                val streams = (0 until urls.length()).map { urls.optString(it) }.filter { it.startsWith("http://") || it.startsWith("https://") }
                val primary = streams.firstOrNull() ?: o.optString("streamUrl")
                if (primary.startsWith("http://") || primary.startsWith("https://")) add(RadioStation(
                    o.optString("id"), o.optString("name"), o.optString("country"), o.optString("tags"), primary,
                    streams.ifEmpty { listOf(primary) }, o.optString("favicon"), o.optInt("bitrate"), o.optString("codec"),
                    o.optBoolean("lastCheckOk"), o.optString("lastCheckTime"), null, null, null, o.optString("homepage")
                ))
            }
        }
    } catch (_: Exception) { emptyList() }

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: MediaLibraryService.LibraryParams?): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(LibraryResult.ofItem(folder("root", "Radioverse"), params))

        override fun onGetChildren(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String, page: Int, pageSize: Int, params: MediaLibraryService.LibraryParams?): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            libraryScope.launch {
                try {
                    val items = when (parentId) {
                        "root" -> listOf(folder("popular", "Popular Stations"), folder("ireland", "Irish Radio"), folder("favourites", "Favourites"), folder("recent", "Recently Played"))
                        "popular" -> browserApi.load().map(::stationItem)
                        "ireland" -> browserApi.loadByCountryCode("ie").map(::stationItem)
                        "favourites" -> savedStations("favourites").map(::stationItem)
                        "recent" -> savedStations("recent").map(::stationItem)
                        else -> emptyList()
                    }
                    val from = (page * pageSize).coerceAtMost(items.size)
                    val to = (from + pageSize).coerceAtMost(items.size)
                    future.set(LibraryResult.ofItemList(items.subList(from, to), params))
                } catch (_: Exception) {
                    future.set(LibraryResult.ofItemList(emptyList(), params))
                }
            }
            return future
        }

        override fun onGetItem(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String): ListenableFuture<LibraryResult<MediaItem>> {
            val item = stationCache[mediaId]?.let(::stationItem)
            return if (item != null) Futures.immediateFuture(LibraryResult.ofItem(item, null))
            else Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
        }

        override fun onAddMediaItems(mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: List<MediaItem>): ListenableFuture<List<MediaItem>> {
            val resolved = mediaItems.map { requested ->
                if (requested.localConfiguration != null) requested
                else stationCache[requested.mediaId]?.let { stationItem(it) } ?: requested
            }
            return Futures.immediateFuture(resolved)
        }
    }
    private val metadataScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val metadataHttp = OkHttpClient()
    private var metadataJob: Job? = null
    private var onicMetadataJob: Job? = null
    private var yearLookupJob: Job? = null
    private var lastYearLookupTrack = ""
    private val yearLookupCache = mutableMapOf<String, String>()
    private var lastDirectoryTrack = ""
    private var lastOnicTrack = ""
    private var lastStreamMetadataAt = 0L
    private var activeMetadataStationId = ""
    // Keep station identity separate from Media3's title, which is replaced with the live song for Android Auto.
    private var activeMetadataStationName = ""

    // Publish track details to the Media3 player item as well as the phone UI.
    // The MediaSession exposes this metadata to Android Auto and Bluetooth AVRCP.
    private fun publishTrackMetadata(artist: String, title: String, year: String) {
        val cleanArtist = artist.trim()
        val cleanTitle = title.trim()
        if (cleanArtist.isBlank() && cleanTitle.isBlank()) return
        val index = player.currentMediaItemIndex
        val currentItem = player.currentMediaItem
        if (index >= 0 && currentItem != null) {
            val updatedMetadata = currentItem.mediaMetadata.buildUpon()
                .setTitle(cleanTitle.ifBlank { currentItem.mediaMetadata.title })
                .setArtist(cleanArtist.ifBlank { currentItem.mediaMetadata.artist })
                .build()
            player.replaceMediaItem(index, currentItem.buildUpon().setMediaMetadata(updatedMetadata).build())
        }
        trackInfoListener?.invoke(cleanArtist, cleanTitle, year)
        if (year.isBlank() && cleanArtist.isNotBlank() && cleanTitle.isNotBlank()) {
            lookupReleaseYear(cleanArtist, cleanTitle)
        }
    }

    // MusicBrainz supplies the earliest known release date for a recording.
    // Look up only when a track changes, cache results, and respect its 1 req/sec limit.
    private fun lookupReleaseYear(artist: String, title: String) {
        val key = "${artist.lowercase().trim()}|${title.lowercase().trim()}"
        if (key == lastYearLookupTrack) return
        lastYearLookupTrack = key
        yearLookupJob?.cancel()
        val cached = yearLookupCache[key]
        if (!cached.isNullOrBlank()) {
            if (player.currentMediaItem != null && lastYearLookupTrack == key) {
                trackInfoListener?.invoke(artist, title, cached)
            }
            return
        }
        yearLookupJob = metadataScope.launch {
            try {
                delay(1_100)
                val query = "recording:\"$title\" AND artist:\"$artist\""
                val encoded = URLEncoder.encode(query, "UTF-8")
                val result = withContext(Dispatchers.IO) {
                    val request = Request.Builder()
                        .url("https://musicbrainz.org/ws/2/recording/?query=$encoded&fmt=json&limit=5")
                        .header("User-Agent", "RADIOVERSE/1.0 (radio metadata lookup)")
                        .header("Accept", "application/json")
                        .build()
                    metadataHttp.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) null
                        else JSONObject(response.body?.string().orEmpty())
                    }
                }
                if (result != null && lastYearLookupTrack == key) {
                    val recordings = result.optJSONArray("recordings")
                    var bestYear = ""
                    var bestScore = -1
                    if (recordings != null) {
                        for (i in 0 until recordings.length()) {
                            val recording = recordings.optJSONObject(i) ?: continue
                            val score = recording.optString("score").toIntOrNull() ?: 0
                            val returnedTitle = recording.optString("title").trim()
                            val credits = recording.optJSONArray("artist-credit")
                            val returnedArtists = buildString {
                                if (credits != null) for (j in 0 until credits.length()) {
                                    val credit = credits.optJSONObject(j) ?: continue
                                    append(credit.optJSONObject("artist")?.optString("name").orEmpty())
                                }
                            }
                            val normalize: (String) -> String = {
                                it.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")
                            }
                            val exactMatch = normalize(returnedTitle) == normalize(title) &&
                                normalize(returnedArtists).contains(normalize(artist))
                            val date = recording.optString("first-release-date")
                            val releaseYear = date.take(4).takeIf { it.matches(Regex("\\d{4}")) }.orEmpty()
                            if (exactMatch && score >= 90 && releaseYear.isNotBlank() && score > bestScore) {
                                bestScore = score
                                bestYear = releaseYear
                            }
                        }
                    }
                    yearLookupCache[key] = bestYear
                    if (bestYear.isNotBlank()) trackInfoListener?.invoke(artist, title, bestYear)
                }
            } catch (_: Exception) { }
        }
    }

    private fun publishStreamMetadata(rawTitle: String, rawArtist: String) {
        val value = rawTitle.trim()
        if (value.isBlank()) return
        val parsed = parseIcyTitle(value)
        val artist = rawArtist.trim().ifBlank { parsed.first }
        val title = if (value.contains(" - ")) parsed.second else value
        val stationName = activeMetadataStationName.ifBlank { player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty() }
        if (title.isBlank() || value.equals(stationName, ignoreCase = true)) return

        // Many stations send a fixed station name or slogan in their ICY block.
        // Display a useful title if present, but only treat artist + title as live
        // song metadata. Otherwise Tuneping must remain eligible as a fallback.
        if (artist.isNotBlank() && !title.equals(stationName, ignoreCase = true)) {
            lastStreamMetadataAt = System.currentTimeMillis()
        }
        val year = Regex("""\b(?:19|20)\d{2}\b""").find("$value $artist")?.value.orEmpty()
        publishTrackMetadata(artist, title, year)
    }

    override fun onCreate() {
        super.onCreate()
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android) RADIOVERSE/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(20000)
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            // Let Android manage audio focus so another music app (including
            // MyRadio) pauses Radioverse instead of both apps playing together.
            .build()
            .also { it.setAudioAttributes(AudioAttributes.DEFAULT, true) }
        // ICY metadata belongs to the actual ExoPlayer in this service. A MediaController
        // does not reliably forward timed stream metadata to the app UI.
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                metadataJob?.cancel()
                onicMetadataJob?.cancel()
                onicMetadataJob = null
                lastDirectoryTrack = ""
                lastOnicTrack = ""
                lastStreamMetadataAt = 0L
                activeMetadataStationId = mediaItem?.mediaId.orEmpty()
                activeMetadataStationName = mediaItem?.mediaMetadata?.title?.toString().orEmpty()
                if (player.isPlaying && activeMetadataStationId.isNotBlank()) startDirectoryMetadataFallback(activeMetadataStationId)
                if (player.isPlaying && isOnicHits(mediaItem)) startOnicHitsMetadataFallback()
                if (player.isPlaying && rteNowPlayingUrl(mediaItem) != null) startRteMetadataFallback()
                if (player.isPlaying && irishPlaylistSlug(mediaItem) != null) startIrishPlaylistMetadataFallback(mediaItem)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying && activeMetadataStationId.isNotBlank()) {
                    startDirectoryMetadataFallback(activeMetadataStationId)
                    if (isOnicHits(player.currentMediaItem)) startOnicHitsMetadataFallback()
                    if (rteNowPlayingUrl(player.currentMediaItem) != null) startRteMetadataFallback()
                    if (irishPlaylistSlug(player.currentMediaItem) != null) startIrishPlaylistMetadataFallback(player.currentMediaItem)
                } else {
                    metadataJob?.cancel()
                    metadataJob = null
                    onicMetadataJob?.cancel()
                    onicMetadataJob = null
                }
            }

            override fun onMetadata(metadata: Metadata) {
                var id3Title = ""
                var id3Artist = ""
                for (index in 0 until metadata.length()) {
                    when (val entry = metadata[index]) {
                        is IcyInfo -> {
                            val rawTitle = entry.title.orEmpty()
                            if (rawTitle.isNotBlank()) publishStreamMetadata(rawTitle, "")
                        }
                        is TextInformationFrame -> {
                            when (entry.id) {
                                "TIT2" -> id3Title = entry.value.orEmpty()
                                "TPE1", "TPE2" -> if (id3Artist.isBlank()) id3Artist = entry.value.orEmpty()
                            }
                        }
                    }
                }
                if (id3Title.isNotBlank()) publishStreamMetadata(id3Title, id3Artist)
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                val title = mediaMetadata.title?.toString().orEmpty()
                val stationTitle = stationNameFor(player.currentMediaItem)
                if (title.isNotBlank() && !title.equals(stationTitle, ignoreCase = true)) {
                    publishStreamMetadata(
                        title,
                        mediaMetadata.artist?.toString().orEmpty()
                            .ifBlank { mediaMetadata.albumArtist?.toString().orEmpty() }
                    )
                }
            }
        })
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        mediaSession = MediaLibrarySession.Builder(this, player, libraryCallback)
            .setSessionActivity(openAppIntent)
            .build()
    }

    private fun stationNameFor(item: MediaItem?): String {
        if (item == null) return ""
        return if (item.mediaId == activeMetadataStationId && activeMetadataStationName.isNotBlank()) {
            activeMetadataStationName
        } else {
            item.mediaMetadata.title?.toString().orEmpty()
        }
    }

    private fun rteNowPlayingUrl(item: MediaItem?): String? {
        val name = stationNameFor(item)
            .lowercase().replace("é", "e").replace("í", "i")
        val feed = when {
            name.contains("raidio na gaeltachta") || name.contains("r na g") ->
                "rteraidionagaeltachta"
            name.contains("2fm") -> "rte2fm"
            name.contains("lyric") -> "rtelyricfm"
            name.contains("gold") -> "rtegold"
            name.contains("radio 1") || name == "rte 1" || name.contains("rte radio 1") ->
                "rteradio1"
            else -> return null
        }
        return "https://onair.radioapi.io/rte/$feed/onair.json"
    }

    private fun isOnicHits(item: MediaItem?): Boolean {
        val stationName = stationNameFor(item)
        return stationName.contains("onic hits", ignoreCase = true)
    }

    // IrishRadioLive exposes a live "LIVE - date time - artist - title" entry for
    // both Dublin's Q102 and FM104. Use this station-specific source only for
    // those exact stations; never apply its results to another stream.
    private fun irishPlaylistSlug(item: MediaItem?): String? {
        val name = stationNameFor(item).lowercase()
        return when {
            name.contains("q102") -> "dublin-s-q102"
            name.contains("fm104") -> "fm104"
            else -> null
        }
    }

    private fun startIrishPlaylistMetadataFallback(item: MediaItem?) {
        val slug = irishPlaylistSlug(item) ?: return
        onicMetadataJob?.cancel()
        onicMetadataJob = metadataScope.launch {
            val liveTrackPattern = Regex(
                """LIVE\s*[-–]\s*\d{2}\.\d{2}\s+\d{2}:\d{2}\s*[-–]\s*(.+?)(?:\n|$)""",
                RegexOption.IGNORE_CASE
            )
            while (isActive && player.isPlaying && irishPlaylistSlug(player.currentMediaItem) == slug) {
                try {
                    val body = withContext(Dispatchers.IO) {
                        val request = Request.Builder()
                            .url("https://irishradiolive.com/$slug/playlist")
                            .header("User-Agent", "RADIOVERSE/1.0")
                            .header("Accept", "text/html")
                            .header("Cache-Control", "no-cache")
                            .build()
                        metadataHttp.newCall(request).execute().use { response ->
                            if (response.isSuccessful) response.body?.string() else null
                        }
                    }
                    if (!body.isNullOrBlank() && irishPlaylistSlug(player.currentMediaItem) == slug) {
                        val visibleText = Html.fromHtml(body, Html.FROM_HTML_MODE_LEGACY).toString()
                            .replace('\r', '\n')
                        val match = liveTrackPattern.find(visibleText)
                        val track = match?.groupValues?.getOrNull(1)?.trim().orEmpty()
                        val separator = track.indexOf(" - ")
                        if (separator > 0 && separator < track.length - 3) {
                            val artist = track.substring(0, separator).trim()
                            val title = track.substring(separator + 3).trim()
                            if (artist.isNotBlank() && title.isNotBlank()) {
                                val fingerprint = "$artist|$title"
                                if (fingerprint != lastOnicTrack) {
                                    lastOnicTrack = fingerprint
                                    val year = Regex("""\b(?:19|20)\d{2}\b""")
                                        .find("$artist $title")?.value.orEmpty()
                                    publishTrackMetadata(artist, title, year)
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    // The regular stream and Tuneping sources remain available.
                }
                delay(45_000)
            }
        }
    }

    private fun startRteMetadataFallback() {
        onicMetadataJob?.cancel()
        onicMetadataJob = metadataScope.launch {
            while (isActive && player.isPlaying && rteNowPlayingUrl(player.currentMediaItem) != null) {
                try {
                    val url = rteNowPlayingUrl(player.currentMediaItem) ?: break
                    val row = withContext(Dispatchers.IO) {
                        val request = Request.Builder().url(url)
                            .header("User-Agent", "RADIOVERSE/1.0")
                            .header("Accept", "application/json")
                            .header("Cache-Control", "no-cache")
                            .build()
                        metadataHttp.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) null
                            else JSONObject(response.body?.string().orEmpty())
                        }
                    }
                    if (row != null && rteNowPlayingUrl(player.currentMediaItem) == url) {
                        // RTÉ's current feed wraps the live item in a "nowplaying"
                        // array. Older variants exposed the fields at the root, so
                        // accept both shapes to keep the fallback resilient.
                        val nowPlaying = row.optJSONArray("nowplaying")
                        val live = if (nowPlaying != null && nowPlaying.length() > 0) {
                            (0 until nowPlaying.length()).asSequence()
                                .mapNotNull { nowPlaying.optJSONObject(it) }
                                .firstOrNull { it.optString("status").equals("playing", true) }
                                ?: nowPlaying.optJSONObject(0)
                        } else row
                        if (live != null) {
                            val status = live.optString("status")
                            val artist = live.optString("artist").trim()
                            val title = live.optString("title").trim()
                            val timestamp = live.optString("time")
                            val fresh = try {
                                val instant = java.time.Instant.parse(timestamp)
                                java.time.Duration.between(instant, java.time.Instant.now()).seconds in 0..900
                            } catch (_: Exception) { false }
                            if ((status.isBlank() || status.equals("playing", true)) &&
                                artist.isNotBlank() && title.isNotBlank() && fresh) {
                                val fingerprint = "$artist|$title"
                                if (fingerprint != lastOnicTrack) {
                                    lastOnicTrack = fingerprint
                                    val year = Regex("""\b(?:19|20)\d{2}\b""")
                                        .find("$artist $title")?.value.orEmpty()
                                    publishTrackMetadata(artist, title, year)
                                }
                            }
                        }
                    }
                } catch (_: Exception) { }
                delay(45_000)
            }
        }
    }

    // IrishRadioLive currently publishes a live ONIC Hits playlist entry even when
    // the audio stream itself supplies no ICY song metadata. Poll only while ONIC
    // Hits is actively playing; never apply this feed to another ONIC channel.
    private fun startOnicHitsMetadataFallback() {
        onicMetadataJob?.cancel()
        onicMetadataJob = metadataScope.launch {
            val liveTrackPattern = Regex(
                """LIVE\s*[-–]\s*\d{2}\.\d{2}\s+\d{2}:\d{2}\s*[-–]\s*(.+?)(?:\n|$)""",
                RegexOption.IGNORE_CASE
            )
            while (isActive && player.isPlaying && isOnicHits(player.currentMediaItem)) {
                try {
                    val body = withContext(Dispatchers.IO) {
                        val request = Request.Builder()
                            .url("https://irishradiolive.com/onic/playlist")
                            .header("User-Agent", "RADIOVERSE/1.0")
                            .header("Accept", "text/html")
                            .header("Cache-Control", "no-cache")
                            .build()
                        metadataHttp.newCall(request).execute().use { response ->
                            if (response.isSuccessful) response.body?.string() else null
                        }
                    }
                    if (!body.isNullOrBlank() && isOnicHits(player.currentMediaItem)) {
                        val visibleText = Html.fromHtml(body, Html.FROM_HTML_MODE_LEGACY).toString()
                            .replace('\r', '\n')
                        val match = liveTrackPattern.find(visibleText)
                        val track = match?.groupValues?.getOrNull(1)?.trim().orEmpty()
                        val separator = track.indexOf(" - ")
                        if (separator > 0 && separator < track.length - 3) {
                            val artist = track.substring(0, separator).trim()
                            val title = track.substring(separator + 3).trim()
                            if (artist.isNotBlank() && title.isNotBlank()) {
                                val fingerprint = "$artist|$title"
                                if (fingerprint != lastOnicTrack) {
                                    lastOnicTrack = fingerprint
                                    val year = Regex("""\b(?:19|20)\d{2}\b""")
                                        .find("$artist $title")?.value.orEmpty()
                                    publishTrackMetadata(artist, title, year)
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    // Keep the normal stream and Tuneping sources available if the
                    // third-party playlist is temporarily unavailable.
                }
                delay(45_000)
            }
        }
    }

    private fun startDirectoryMetadataFallback(stationId: String) {
        metadataJob?.cancel()
        metadataJob = metadataScope.launch {
            // Tuneping indexes public stream metadata and Icecast/Shoutcast status pages.
            // Poll conservatively to respect its anonymous per-IP daily quota.
            while (isActive && player.isPlaying && activeMetadataStationId == stationId) {
                try {
                    // Prefer live stream metadata. The directory is only a fallback when
                    // the stream has not supplied a title recently.
                    val result = withContext(Dispatchers.IO) {
                        val url = "https://api.tuneping.com/v1/now-playing?station_ids=" +
                            Uri.encode(stationId) + "&max_age_seconds=900"
                        val request = Request.Builder().url(url)
                            .header("User-Agent", "RADIOVERSE/1.0")
                            .header("Accept", "application/json")
                            .build()
                        metadataHttp.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) null
                            else {
                                val root = JSONObject(response.body?.string().orEmpty())
                                val rows = root.optJSONArray("data")
                                if (rows == null || rows.length() == 0) null else rows.optJSONObject(0)
                            }
                        }
                    }
                    if (result != null && System.currentTimeMillis() - lastStreamMetadataAt > 3 * 60 * 1000L) {
                        val rowStationId = result.optJSONObject("station")?.optString("id").orEmpty()
                        val classification = result.optString("classification")
                        val artist = result.optString("artist").trim()
                        val title = result.optString("title").trim()
                        val confirmedAt = result.optString("confirmed_at")
                        val fresh = try {
                            val instant = java.time.Instant.parse(confirmedAt)
                            java.time.Duration.between(instant, java.time.Instant.now()).seconds in 0..900
                        } catch (_: Exception) { false }
                        if (rowStationId == stationId && classification == "song" && artist.isNotBlank() && title.isNotBlank() && fresh) {
                            val fingerprint = "$artist|$title"
                            if (fingerprint != lastDirectoryTrack) {
                                lastDirectoryTrack = fingerprint
                                val year = Regex("""\b(?:19|20)\d{2}\b""")
                                    .find("$artist $title")?.value.orEmpty()
                                publishTrackMetadata(artist, title, year)
                            }
                        }
                    }
                } catch (_: Exception) {
                    // The stream listener remains the primary source; directory fallback is best-effort.
                }
                delay(180_000)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    override fun onDestroy() {
        metadataJob?.cancel()
        onicMetadataJob?.cancel()
        metadataScope.cancel()
        mediaSession.release()
        player.release()
        super.onDestroy()
    }
}

class RadioPlayer(context: Context) {
    private var controller: MediaController? = null
    private var pendingStation: RadioStation? = null
    private var activeStation: RadioStation? = null
    private var streamIndex = 0
    private var fallbackStations: List<RadioStation> = emptyList()
    private var fallbackIndex = 0
    var onStationChanged: ((RadioStation) -> Unit)? = null
    var onError: ((String) -> Unit)? = null
    var onStreamChanged: ((String) -> Unit)? = null
    var onTrackInfo: ((String, String, String) -> Unit)? = null
    var onPlaybackChanged: ((Boolean) -> Unit)? = null
    var onMediaItemChanged: ((MediaItem?) -> Unit)? = null
    val currentMediaItem: MediaItem? get() = controller?.currentMediaItem
    val currentPositionMs: Long get() = controller?.currentPosition ?: 0L
    val durationMs: Long get() = controller?.duration?.takeIf { it > 0L && it != androidx.media3.common.C.TIME_UNSET } ?: 0L
    val isBuffering: Boolean get() = controller?.playbackState == androidx.media3.common.Player.STATE_BUFFERING

    init {
        val appContext = context.applicationContext
        RadioPlaybackService.trackInfoListener = { artist, title, year ->
            onTrackInfo?.invoke(artist, title, year)
        }
        appContext.startService(Intent(appContext, RadioPlaybackService::class.java))
        val token = SessionToken(appContext, ComponentName(appContext, RadioPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        future.addListener({
            try {
                controller = future.get()
                controller?.addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        tryNextStream()
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        onPlaybackChanged?.invoke(isPlaying && controller?.playbackState == Player.STATE_READY)
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        onPlaybackChanged?.invoke(controller?.isPlaying == true && playbackState == Player.STATE_READY)
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        onMediaItemChanged?.invoke(mediaItem)
                    }
                })
                onMediaItemChanged?.invoke(controller?.currentMediaItem)
                onPlaybackChanged?.invoke(controller?.isPlaying == true && controller?.playbackState == Player.STATE_READY)
                pendingStation?.let { play(it) }
                pendingStation = null
            } catch (_: Exception) {
                onError?.invoke("Radio playback couldn't start. Please reopen RADIOVERSE.")
            }
        }, Executor { it.run() })
    }

    private fun publishTrackTitle(rawTitle: String, rawArtist: String) {
        val title = rawTitle.trim()
        val artistFromTitle = if (title.contains(" - ")) title.substringBefore(" - ").trim() else ""
        val songFromTitle = if (title.contains(" - ")) title.substringAfter(" - ").trim() else title
        val artist = rawArtist.trim().ifBlank { artistFromTitle }
        val song = songFromTitle.takeUnless { it.equals(activeStation?.name, ignoreCase = true) }.orEmpty()
        val year = Regex("""\b(?:19|20)\d{2}\b""").find("$title $rawArtist")?.value.orEmpty()
        onTrackInfo?.invoke(artist, song, year)
    }

    fun play(station: RadioStation, alternatives: List<RadioStation> = emptyList()) {
        val active = controller
        if (active == null) {
            pendingStation = station
            return
        }
        activeStation = station
        fallbackStations = alternatives.filterNot { it.id == station.id }.distinctBy { it.id }
        fallbackIndex = 0
        streamIndex = 0
        onStationChanged?.invoke(station)
        startCurrentStream()
    }

    private fun startCurrentStream() {
        val active = controller ?: return
        val station = activeStation ?: return
        val url = station.streamUrls.getOrNull(streamIndex) ?: station.streamUrl
        try {
            onError?.invoke("")
            onStreamChanged?.invoke(url)
            val metadata = MediaMetadata.Builder()
                .setTitle(station.name)
                .setArtist(station.country)
                .setArtworkUri(station.favicon.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let(Uri::parse))
                .build()
            val mediaItem = MediaItem.Builder()
                .setMediaId(station.id)
                .setUri(url)
                .setMediaMetadata(metadata)
                .build()
            active.setMediaItem(mediaItem)
            onMediaItemChanged?.invoke(mediaItem)
            active.prepare()
            active.playWhenReady = true
        } catch (_: Exception) {
            tryNextStream()
        }
    }

    private fun tryNextStream() {
        val station = activeStation ?: return
        if (streamIndex + 1 < station.streamUrls.size) {
            streamIndex++
            startCurrentStream()
        } else if (fallbackIndex < fallbackStations.size) {
            val next = fallbackStations[fallbackIndex++]
            activeStation = next
            streamIndex = 0
            onError?.invoke("Couldn't connect to ${station.name}. Trying ${next.name}…")
            onStationChanged?.invoke(next)
            startCurrentStream()
        } else {
            onError?.invoke("Couldn't connect to any available station. Try another station.")
        }
    }

    fun playPodcast(episode: PodcastEpisode) {
        val active = controller ?: return
        try {
            active.stop()
            val metadata = MediaMetadata.Builder().setTitle(episode.title).setArtist(episode.showTitle)
                .setAlbumTitle("Podcast • " + episode.country)
                .setDisplayTitle(episode.title)
                .setArtworkUri(episode.artworkUrl.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let(Uri::parse)).build()
            val item = MediaItem.Builder().setMediaId(episode.id).setUri(episode.audioUrl).setMediaMetadata(metadata).build()
            active.setMediaItem(item); onMediaItemChanged?.invoke(item); active.prepare(); active.playWhenReady = true
        } catch (_: Exception) { onError?.invoke("This podcast episode could not be played. Try another episode.") }
    }

    fun toggle() {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
    }
}
