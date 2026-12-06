package com.radioverse.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
class RadioBrowserApi {
 private val client=OkHttpClient()
 suspend fun load(query:String=""):List<RadioStation> = withContext(Dispatchers.IO) {
  val endpoint=if(query.isBlank()) "https://de1.api.radio-browser.info/json/stations/topclick/80" else "https://de1.api.radio-browser.info/json/stations/search?name="+java.net.URLEncoder.encode(query,"UTF-8")+"&limit=80&hidebroken=true&order=clickcount&reverse=true"
  val req=Request.Builder().url(endpoint).header("User-Agent","RADIOVERSE/1.0").build()
  client.newCall(req).execute().use { response -> if(!response.isSuccessful) error("Radio directory unavailable (${response.code})"); val a=JSONArray(response.body?.string().orEmpty()); buildList { for(i in 0 until a.length()){ val o=a.getJSONObject(i); val stream=o.optString("url_resolved").ifBlank{ o.optString("url") }; if(stream.startsWith("http")) add(RadioStation(o.optString("stationuuid"),o.optString("name","Unknown station"),o.optString("country"),o.optString("tags"),stream)) } } }
 }
}
