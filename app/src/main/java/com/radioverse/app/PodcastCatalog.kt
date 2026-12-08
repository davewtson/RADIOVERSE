package com.radioverse.app

import android.net.Uri
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Public podcast discovery and RSS episode reader.
 *
 * Discovery uses Apple's public Search API; playback URLs always come from
 * each publisher's RSS enclosure. Radioverse does not host or re-upload audio.
 */
data class PodcastCountry(val name: String, val code: String)

data class PodcastCategory(val id: String, val title: String, val searchTerm: String)

data class PodcastShow(
    val id: String,
    val title: String,
    val publisher: String,
    val artworkUrl: String,
    val feedUrl: String,
    val country: String
)

data class PodcastEpisode(
    val id: String,
    val showId: String,
    val showTitle: String,
    val title: String,
    val description: String,
    val audioUrl: String,
    val artworkUrl: String,
    val published: String,
    val duration: String,
    val country: String
)

class PodcastCatalog(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        val countries = listOf(
            PodcastCountry("Ireland", "ie"),
            PodcastCountry("United Kingdom", "gb"),
            PodcastCountry("United States", "us"),
            PodcastCountry("Canada", "ca"),
            PodcastCountry("Australia", "au"),
            PodcastCountry("New Zealand", "nz")
        )

        val categories = listOf(
            PodcastCategory("crime", "True Crime", "true crime"),
            PodcastCategory("comedy", "Comedy", "comedy"),
            PodcastCategory("news", "News & Current Affairs", "news current affairs"),
            PodcastCategory("sport", "Sport", "sport"),
            PodcastCategory("history", "History", "history"),
            PodcastCategory("science", "Science & Technology", "science technology"),
            PodcastCategory("mystery", "Mystery & Thriller", "mystery thriller"),
            PodcastCategory("interviews", "Interviews & Celebrity", "interviews celebrity"),
            PodcastCategory("lifestyle", "Lifestyle", "lifestyle"),
            PodcastCategory("business", "Business & Money", "business finance")
        )
    }

    suspend fun findShows(country: PodcastCountry, category: PodcastCategory, limit: Int = 20): List<PodcastShow> =
        withContext(Dispatchers.IO) {
            val term = URLEncoder.encode(category.searchTerm, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$term&media=podcast&entity=podcast&country=${country.code}&limit=${limit.coerceIn(1, 50)}"
            val json = getJson(url)
            val results = json.optJSONArray("results") ?: return@withContext emptyList()
            val seen = HashSet<String>()
            buildList {
                for (index in 0 until results.length()) {
                    val row = results.optJSONObject(index) ?: continue
                    val feed = row.optString("feedUrl").trim()
                    val title = row.optString("collectionName").trim()
                    val id = row.optLong("collectionId").toString()
                    if (feed.isBlank() || title.isBlank() || id == "0" || !feed.startsWith("https://") || !seen.add(id)) continue
                    add(
                        PodcastShow(
                            id = id,
                            title = title,
                            publisher = row.optString("artistName"),
                            artworkUrl = row.optString("artworkUrl600").ifBlank { row.optString("artworkUrl100") },
                            feedUrl = feed,
                            country = country.name
                        )
                    )
                }
            }
        }

    suspend fun loadEpisodes(show: PodcastShow, limit: Int = 30): List<PodcastEpisode> =
        withContext(Dispatchers.IO) {
            val xml = getText(show.feedUrl)
            parseFeed(show, xml, limit.coerceIn(1, 100))
        }

    private fun getJson(url: String): JSONObject {
        val request = Request.Builder().url(url)
            .header("User-Agent", "RADIOVERSE/1.0 (podcast directory)")
            .header("Accept", "application/json")
            .build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("Podcast search is temporarily unavailable")
            JSONObject(response.body?.string().orEmpty())
        }
    }

    private fun getText(url: String): String {
        val request = Request.Builder().url(url)
            .header("User-Agent", "RADIOVERSE/1.0 (podcast RSS reader)")
            .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml")
            .build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("This podcast feed is temporarily unavailable")
            response.body?.string().orEmpty()
        }
    }

    private fun parseFeed(show: PodcastShow, xml: String, limit: Int): List<PodcastEpisode> {
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        var event = parser.eventType
        var channelLanguage = ""
        var channelArtwork = show.artworkUrl
        val episodes = ArrayList<PodcastEpisode>()
        var insideItem = false
        var title = ""
        var description = ""
        var audio = ""
        var artwork = ""
        var published = ""
        var duration = ""
        var guid = ""

        fun resetItem() {
            title = ""; description = ""; audio = ""; artwork = ""
            published = ""; duration = ""; guid = ""
        }

        while (event != XmlPullParser.END_DOCUMENT && episodes.size < limit) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase()
                    if (tag == "item" || tag == "entry") {
                        insideItem = true
                        resetItem()
                    } else if (!insideItem && tag == "language") {
                        channelLanguage = parser.nextText().trim().lowercase()
                    } else if (!insideItem && tag == "image") {
                        val href = parser.getAttributeValue(null, "href")
                        if (!href.isNullOrBlank()) channelArtwork = href
                    } else if (insideItem) {
                        when (tag) {
                            "title" -> title = parser.nextText().trim()
                            "description", "summary" -> description = parser.nextText().trim()
                            "pubdate", "published", "updated" -> published = parser.nextText().trim()
                            "guid", "id" -> guid = parser.nextText().trim()
                            "itunes:duration", "duration" -> duration = parser.nextText().trim()
                            "enclosure" -> audio = parser.getAttributeValue(null, "url").orEmpty()
                            "link" -> {
                                val rel = parser.getAttributeValue(null, "rel")
                                val type = parser.getAttributeValue(null, "type").orEmpty()
                                if (audio.isBlank() && (rel == "enclosure" || type.startsWith("audio/"))) {
                                    audio = parser.getAttributeValue(null, "href").orEmpty()
                                }
                            }
                            "itunes:image" -> artwork = parser.getAttributeValue(null, "href").orEmpty()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.lowercase()
                    if (tag == "item" || tag == "entry") {
                        insideItem = false
                        if (title.isNotBlank() && audio.startsWith("https://")) {
                            val safeId = (guid.ifBlank { audio }).hashCode().toString()
                            episodes.add(
                                PodcastEpisode(
                                    id = "episode:${show.id}:$safeId",
                                    showId = show.id,
                                    showTitle = show.title,
                                    title = title,
                                    description = description,
                                    audioUrl = audio,
                                    artworkUrl = artwork.ifBlank { channelArtwork },
                                    published = published,
                                    duration = duration,
                                    country = show.country
                                )
                            )
                        }
                    }
                }
            }
            event = parser.next()
        }

        // Explicitly non-English feeds are excluded. Some publishers omit the
        // RSS language element; those remain available from the six English-
        // speaking storefronts, with their show metadata supplied by Apple.
        if (channelLanguage.isNotBlank() && !channelLanguage.startsWith("en")) return emptyList()
        return episodes
    }
}
