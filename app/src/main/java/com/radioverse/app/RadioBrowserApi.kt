package com.radioverse.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder

class RadioBrowserApi {
    private val client = OkHttpClient()

    private suspend fun getArray(path: String): JSONArray = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://de1.api.radio-browser.info/json/$path")
            .header("User-Agent", "RADIOVERSE/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Radio directory unavailable (${response.code})")
            JSONArray(response.body?.string().orEmpty())
        }
    }

    private fun stationsFrom(array: JSONArray): List<RadioStation> = buildList {
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val stream = item.optString("url_resolved").ifBlank { item.optString("url") }
            if (stream.startsWith("http")) {
                add(
                    RadioStation(
                        item.optString("stationuuid"),
                        item.optString("name", "Unknown station"),
                        item.optString("country"),
                        item.optString("tags"),
                        stream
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

    suspend fun loadByTag(tag: String): List<RadioStation> {
        val encoded = URLEncoder.encode(tag, "UTF-8").replace("+", "%20")
        return stationsFrom(getArray("stations/bytag/$encoded?limit=80&hidebroken=true&order=clickcount&reverse=true"))
    }

    suspend fun loadByCountryCode(code: String): List<RadioStation> {\n        val safeCode = URLEncoder.encode(code, "UTF-8")\n        return stationsFrom(getArray("stations/bycountrycodeexact/$safeCode?limit=250&hidebroken=true&order=clickcount&reverse=true"))\n    }\n\n    suspend fun loadByCountry(country: String): List<RadioStation> {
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
