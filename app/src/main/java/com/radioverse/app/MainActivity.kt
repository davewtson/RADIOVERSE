package com.radioverse.app

import android.os.Bundle
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import org.json.JSONArray
import org.json.JSONObject
import android.content.Intent
import android.widget.Toast
import android.location.Geocoder
import android.location.Location
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import java.time.LocalDate

private val Midnight = Color(0xFF071426)
private val CardBlue = Color(0xFF10243D)
private val Neon = Color(0xFF24B8FF)

private val openMusicStations = listOf(
    RadioStation("trustfm-ambient", "TrustFm Radio 1 • Ambient", "Greece", "Creative Commons • Ambient", "https://radio1.trustfm.net/", favicon = "https://www.trustfm.net/radio/favicon.ico", codec = "MP3", homepage = "https://www.trustfm.net/radio/"),
    RadioStation("trustfm-electronic", "TrustFm Radio 2 • Electronic", "Greece", "Creative Commons • Electronic", "https://radio2.trustfm.net/", favicon = "https://www.trustfm.net/radio/favicon.ico", codec = "MP3", homepage = "https://www.trustfm.net/radio/"),
    RadioStation("trustfm-happy", "TrustFm Radio 3 • Happy", "Greece", "Creative Commons • Happy", "https://radio3.trustfm.net/", favicon = "https://www.trustfm.net/radio/favicon.ico", bitrate = 96, codec = "MP3", homepage = "https://www.trustfm.net/radio/"),
    RadioStation("trustfm-dance", "TrustFm Radio 4 • Dance", "Greece", "Creative Commons • Dance", "https://radio4.trustfm.net/", favicon = "https://www.trustfm.net/radio/favicon.ico", codec = "MP3", homepage = "https://www.trustfm.net/radio/")
)

private val artistRadioCatalogue = listOf(
    "ABBA", "AC/DC", "Adele", "Aerosmith", "Alanis Morissette", "Amy Winehouse", "Annie Lennox", "Aretha Franklin",
    "Avicii", "Backstreet Boys", "Barry White", "Bee Gees", "Beyoncé", "Billy Joel", "Billy Idol", "Billie Eilish",
    "Blondie", "Bob Dylan", "Bob Marley", "Bon Jovi", "Bruce Springsteen", "Bruno Mars", "Bryan Adams",
    "Celine Dion", "Cher", "Chicago", "Christina Aguilera", "Coldplay", "David Bowie", "Diana Ross",
    "Dire Straits", "Dolly Parton", "Drake", "Dua Lipa", "Duran Duran", "Eagles", "Ed Sheeran", "Elton John",
    "Elvis Presley", "Eminem", "Ennio Morricone", "Eric Clapton", "Fleetwood Mac", "Foo Fighters", "Frank Sinatra", "George Michael",
    "Green Day", "Guns N' Roses", "Harry Styles", "INXS", "Imagine Dragons", "Janet Jackson", "John Lennon",
    "Johnny Cash", "Justin Bieber", "Justin Timberlake", "Katy Perry", "Kenny Rogers", "Kylie Minogue",
    "Lady Gaga", "Lana Del Rey", "Led Zeppelin", "Lewis Capaldi", "Lionel Richie", "Madonna", "Mariah Carey",
    "Maroon 5", "Meat Loaf", "Metallica", "Michael Bublé", "Michael Jackson", "Miley Cyrus", "Neil Diamond",
    "Neil Young", "Nicki Minaj", "Nirvana", "Oasis", "One Direction", "Ozzy Osbourne", "Paul McCartney",
    "Phil Collins", "Pink", "Pink Floyd", "Prince", "Queen", "Radiohead", "Red Hot Chili Peppers", "Rihanna",
    "Robbie Williams", "Rod Stewart", "Roxette", "Sam Smith", "Shakira", "Sheryl Crow", "Simon & Garfunkel",
    "Simply Red", "Sinead O'Connor", "Spice Girls", "Stevie Wonder", "Sting", "Taylor Swift", "The Beatles",
    "The Beach Boys", "The Clash", "The Cranberries", "The Cure", "The Doors", "The Killers", "The Police",
    "The Rolling Stones", "The Weeknd", "The Who", "Thin Lizzy", "Tina Turner", "Tom Petty", "U2",
    "Van Morrison", "Whitney Houston", "Wham!", "Ziggy Marley", "ZZ Top"
).sortedBy { it.lowercase(Locale.ROOT) }

private val movieComposerCatalogue = listOf(
    "Alan Silvestri", "Alexandre Desplat", "Bear McCreary", "Carter Burwell",
    "Danny Elfman", "Ennio Morricone", "Hans Zimmer", "Howard Shore",
    "James Horner", "James Newton Howard", "Jerry Goldsmith", "John Barry",
    "John Williams", "Ludwig Göransson", "Max Richter", "Michael Giacchino",
    "Nicholas Hooper", "Patrick Doyle", "Ramin Djawadi", "Thomas Newman",
    "Vangelis"
).sortedBy { it.lowercase(Locale.ROOT) }

private fun stationArtworkUrl(station: RadioStation): String {
    val supplied = station.favicon.trim()
    if (supplied.startsWith("https://") || supplied.startsWith("http://")) return supplied
    val homepage = station.homepage.trim()
    if (homepage.startsWith("https://") || homepage.startsWith("http://")) {
        return "https://www.google.com/s2/favicons?domain_url=" + android.net.Uri.encode(homepage) + "&sz=256"
    }
    return ""
}

private fun encodeStations(stations: List<RadioStation>): String {
    val array = JSONArray()
    stations.forEach { s ->
        array.put(JSONObject().apply {
            put("id", s.id); put("name", s.name); put("country", s.country); put("tags", s.tags)
            put("streamUrl", s.streamUrl); put("streamUrls", JSONArray(s.streamUrls))
            put("favicon", s.favicon); put("homepage", s.homepage); put("bitrate", s.bitrate); put("codec", s.codec); put("lastCheckOk", s.lastCheckOk); put("lastCheckTime", s.lastCheckTime)
            put("geoLat", s.geoLat ?: JSONObject.NULL); put("geoLong", s.geoLong ?: JSONObject.NULL); put("geoDistanceMeters", s.geoDistanceMeters ?: JSONObject.NULL)
        })
    }
    return array.toString()
}

private fun decodeStations(raw: String?): List<RadioStation> = try {
    val array = JSONArray(raw ?: "[]")
    buildList {
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            val urls = o.optJSONArray("streamUrls") ?: JSONArray().put(o.optString("streamUrl"))
            add(RadioStation(o.optString("id"), o.optString("name"), o.optString("country"), o.optString("tags"),
                o.optString("streamUrl"), (0 until urls.length()).map { urls.optString(it) },
                o.optString("favicon"), o.optInt("bitrate"), o.optString("codec"), o.optBoolean("lastCheckOk"), o.optString("lastCheckTime"),
                o.optDouble("geoLat").takeIf { o.has("geoLat") && !o.isNull("geoLat") },
                o.optDouble("geoLong").takeIf { o.has("geoLong") && !o.isNull("geoLong") },
                o.optDouble("geoDistanceMeters").takeIf { o.has("geoDistanceMeters") && !o.isNull("geoDistanceMeters") }, o.optString("homepage")))
        }
    }
} catch (_: Exception) { emptyList() }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
        val player = RadioPlayer(this)
        setContent {
            val currentDensity = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    density = currentDensity.density,
                    fontScale = currentDensity.fontScale * 0.9216f
                )
            ) {
                RadioverseScreen(RadioBrowserApi(), player)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioverseScreen(api: RadioBrowserApi, player: RadioPlayer) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val passportPrefs = remember { context.getSharedPreferences("radioverse_passport", android.content.Context.MODE_PRIVATE) }
    var visitedCountries by remember { mutableStateOf(passportPrefs.getStringSet("visited", emptySet())?.toSet() ?: emptySet()) }
    var passportExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var artistRadioSearch by remember { mutableStateOf(false) }
    var openMusicTab by remember { mutableStateOf(false) }
    var openMusicQuery by remember { mutableStateOf("") }
    var artistQuery by remember { mutableStateOf("") }
    var artistComposerCategory by remember { mutableStateOf("Artists") }
    var selectedArtistName by remember { mutableStateOf<String?>(null) }
    var stations by remember { mutableStateOf(decodeStations(context.getSharedPreferences("radioverse_library", android.content.Context.MODE_PRIVATE).getString("popular_cache", null))) }
    var current by remember { mutableStateOf<RadioStation?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var currentArtist by remember { mutableStateOf("") }
    var currentTrackTitle by remember { mutableStateOf("") }
    var currentYear by remember { mutableStateOf("") }
    var isPlaying by remember { mutableStateOf(false) }
    var playerExpanded by remember { mutableStateOf(false) }
    var takeMeTransitionStation by remember { mutableStateOf<RadioStation?>(null) }
    var takeMeLoading by remember { mutableStateOf(false) }
    var announceTakeMePlaying by remember { mutableStateOf(false) }
    var activePodcastTitle by remember { mutableStateOf("") }
    var activePodcastShow by remember { mutableStateOf("") }
    var activePodcastArtwork by remember { mutableStateOf("") }
    var activePodcast by remember { mutableStateOf(false) }
    var activeMediaItemId by remember { mutableStateOf<String?>(null) }

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val libraryPrefs = remember { context.getSharedPreferences("radioverse_library", android.content.Context.MODE_PRIVATE) }
    var favouriteStations by remember { mutableStateOf(decodeStations(libraryPrefs.getString("favourites", "[]"))) }
    var recentStations by remember { mutableStateOf(decodeStations(libraryPrefs.getString("recent", "[]"))) }
    val playbackPrefs = remember { context.getSharedPreferences("radioverse_settings", android.content.Context.MODE_PRIVATE) }
    var resumeLastOnStartup by remember { mutableStateOf(playbackPrefs.getBoolean("resume_last_station", false)) }

    SideEffect {
        player.onError = { message ->
            playbackError = message
            if (message.isNotBlank() && announceTakeMePlaying) {
                takeMeLoading = false
                takeMeTransitionStation = null
                announceTakeMePlaying = false
            }
        }
        player.onTrackInfo = { artist, title, year -> currentArtist = artist; currentTrackTitle = title; currentYear = year }
        player.onMediaItemChanged = { item ->
            activeMediaItemId = item?.mediaId
            val podcast = item?.mediaId?.startsWith("episode:") == true ||
                item?.mediaMetadata?.albumTitle?.toString().orEmpty().startsWith("Podcast", ignoreCase = true)
            activePodcast = podcast
            if (podcast) {
                activePodcastTitle = item?.mediaMetadata?.title?.toString().orEmpty()
                activePodcastShow = item?.mediaMetadata?.artist?.toString().orEmpty()
                activePodcastArtwork = item?.mediaMetadata?.artworkUri?.toString().orEmpty()
                current = null
            } else {
                activePodcastTitle = ""; activePodcastShow = ""; activePodcastArtwork = ""
                if (item != null) recentStations.firstOrNull { it.id == item.mediaId }?.let { current = it }
            }
        }
        player.onPlaybackChanged = { playing ->
            isPlaying = playing
            if (playing && announceTakeMePlaying) {
                takeMeLoading = false
                takeMeTransitionStation = null
                Toast.makeText(context, "NOW PLAYING • ${current?.name ?: "RADIOVERSE"}", Toast.LENGTH_SHORT).show()
                announceTakeMePlaying = false
            }
        }
        player.onStationChanged = { station -> current = station; currentArtist = ""; currentTrackTitle = ""; currentYear = "" }
    }
    var favourites by remember { mutableStateOf(favouriteStations.map { it.id }.toSet()) }
    var favouriteTab by remember { mutableStateOf(false) }
    var artistsTab by remember { mutableStateOf(false) }
    var worldTourTab by remember { mutableStateOf(false) }
    var recentTab by remember { mutableStateOf(false) }
    var settingsTab by remember { mutableStateOf(false) }
    var localRadioTab by remember { mutableStateOf(false) }
    val podcastPrefs = remember { context.getSharedPreferences("radioverse_podcasts", android.content.Context.MODE_PRIVATE) }
    var podcastsTab by remember { mutableStateOf(false) }
    // Podcast playback can reconnect in the background, but app launch always opens the main radio screen.
    var localCity by remember { mutableStateOf("") }
    var localMessage by remember { mutableStateOf("Find stations near your current location, or search a town or city.") }
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    var browseMode by remember { mutableStateOf("Popular") }
    var genreGroup by remember { mutableStateOf("Music") }
    val today = LocalDate.now()
    val christmasCategoryActive = today.year >= 2027 && (today.monthValue == 12 || (today.monthValue == 1 && today.dayOfMonth == 1))
    val musicGenres = (if (christmasCategoryActive) listOf("Christmas") else emptyList()) + listOf("Blues", "Classic Rock", "60s", "70s", "80s", "90s", "Jazz", "Country", "Pop", "Metal", "Soul", "Reggae", "Classical", "Folk", "R&B", "Disco", "Oldies", "Easy Listening", "World Music", "Irish Traditional")
    val radioCategories = listOf("News", "Sports", "Talk Radio", "Comedy", "Podcasts", "Religious", "Local Radio")
    val genreTags = mapOf("Christmas" to "christmas", "Dance / EDM" to "electronic", "Hip-Hop / Rap" to "hip hop", "R&B" to "rnb", "Easy Listening" to "easy listening", "World Music" to "world", "Irish Traditional" to "irish", "Classic Rock" to "classic rock", "Talk Radio" to "talk", "Podcasts" to "podcast", "Local Radio" to "local")
    val countries = listOf("Ireland", "USA", "United Kingdom", "Canada", "France", "Germany", "Spain", "Australia", "New Zealand")
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    val genreCache = remember { mutableMapOf<String, List<RadioStation>>() }
    var stationLoadJob by remember { mutableStateOf<Job?>(null) }
    var selectedCountry by remember { mutableStateOf<String?>(null) }
    var randomDestination by remember { mutableStateOf<String?>(null) }
    var randomStationName by remember { mutableStateOf<String?>(null) }

    fun runLoad(block: suspend () -> List<RadioStation>) {
        stationLoadJob?.cancel()
        stationLoadJob = scope.launch {
            loading = stations.isEmpty()
            error = null
            try {
                var loaded: List<RadioStation>? = null
                var failure: Exception? = null
                // Keep the cached station list visible while the live directory
                // warms up. A cold-start directory hiccup should retry quietly,
                // not interrupt the screen with a failure toast.
                repeat(4) { attempt ->
                    if (loaded == null) {
                        try {
                            loaded = block()
                        } catch (e: Exception) {
                            failure = e
                            if (attempt < 3) delay(1_000L * (attempt + 1))
                        }
                    }
                }
                if (loaded != null) {
                    stations = loaded!!
                    if (browseMode == "Popular" && query.isBlank()) {
                        libraryPrefs.edit().putString("popular_cache", encodeStations(loaded!!)).apply()
                    }
                } else if (stations.isEmpty()) {
                    error = failure?.message ?: "Unable to load stations"
                } else {
                    // Keep showing the last saved results; the next refresh can retry.
                    error = null
                }
                if (failure != null && loaded == null) {
                    takeMeLoading = false
                    takeMeTransitionStation = null
                    announceTakeMePlaying = false
                }
            } finally {
                loading = false
            }
        }
    }

    fun loadNearbyAt(latitude: Double, longitude: Double, label: String) {
        localMessage = "Finding stations near " + label + "…"
        selectedGenre = null
        selectedCountry = null
        browseMode = "Local"
        runLoad {
            val nearby = api.loadNearby(latitude, longitude, 50).toMutableList()

            // Dublin City FM is a verified Dublin local station, but it can be
            // absent from Radio Browser's geo-tagged results. Add its official
            // stream to Local Radio only when the listener is within 50 km.
            val dublinCityFmDistance = FloatArray(1)
            Location.distanceBetween(
                latitude, longitude, 53.3498, -6.2786, dublinCityFmDistance
            )
            if (dublinCityFmDistance[0] <= 50_000f &&
                nearby.none { it.name.contains("Dublin City FM", ignoreCase = true) }
            ) {
                nearby.add(
                    RadioStation(
                        id = "dublin-city-fm",
                        name = "Dublin City FM",
                        country = "Ireland",
                        tags = "local, community, talk, music, news",
                        streamUrl = "https://listen-dublincity.sharp-stream.com/dublin_city.mp3",
                        streamUrls = listOf("https://listen-dublincity.sharp-stream.com/dublin_city.mp3"),
                        bitrate = 128,
                        codec = "MP3",
                        geoLat = 53.3498,
                        geoLong = -6.2786,
                        geoDistanceMeters = dublinCityFmDistance[0].toDouble(),
                        homepage = "https://dublincityfm.ie/"
                    )
                )
            }

            localMessage = if (nearby.isEmpty()) "No stations with mapped locations found within 50 km. Try a town or city search." else nearby.size.toString() + " nearby stations found around " + label + "."
            nearby.sortedBy { it.geoDistanceMeters ?: Double.MAX_VALUE }
        }
    }

    fun requestNearbyLocation() {
        val fine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) { localMessage = "Allow location access to find nearby stations."; return }
        localMessage = "Getting your location…"
        try {
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, CancellationTokenSource().token)
                .addOnSuccessListener { location ->
                    if (location != null) loadNearbyAt(location.latitude, location.longitude, "your location")
                    else localMessage = "Couldn\u0027t get a location fix. Try searching by town or city."
                }
                .addOnFailureListener { localMessage = "Location unavailable. Try searching by town or city." }
        } catch (_: SecurityException) { localMessage = "Location permission is needed to find nearby stations." }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) requestNearbyLocation()
        else localMessage = "Location permission declined. You can search by town or city instead."
    }

    fun startLocalRadio() {
        localRadioTab = true; worldTourTab = false; favouriteTab = false; recentTab = false; settingsTab = false; query = ""
        if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED || context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) requestNearbyLocation()
        else locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    fun searchLocalCity(city: String) {
        if (city.isBlank()) { localMessage = "Enter a town or city first."; return }
        localMessage = "Looking up " + city + "…"
        scope.launch {
            try {
                val address = withContext(Dispatchers.IO) { Geocoder(context, Locale.getDefault()).getFromLocationName(city, 1)?.firstOrNull() }
                if (address == null) localMessage = "Couldn\u0027t find " + city + ". Try another place name."
                else loadNearbyAt(address.latitude, address.longitude, address.locality ?: address.subAdminArea ?: city)
            } catch (_: Exception) { localMessage = "Couldn\u0027t look up that place. Check your connection and try again." }
        }
    }
    fun refresh(term: String = query) {
        artistRadioSearch = false
        selectedGenre = null
        selectedCountry = null
        browseMode = if (term.isBlank()) "Popular" else "Search"
        runLoad { api.load(term) }
    }

    fun chooseGenre(genre: String) {
        query = ""
        browseMode = "Genre"
        selectedGenre = genre
        selectedCountry = null
        val cached = genreCache[genre.lowercase()]
        if (cached != null) {
            stationLoadJob?.cancel()
            stations = cached
            loading = false
            error = null
            return
        }
        runLoad {
            api.loadByTag(genre).also { result ->
                if (result.isNotEmpty()) genreCache[genre.lowercase()] = result
            }
        }
    }

    fun chooseCountry(country: String) {
        query = ""
        browseMode = "Country"
        selectedCountry = country
        selectedGenre = null
        runLoad {
            when (country) {
                "Ireland" -> api.loadByCountryCode("ie")
                "USA" -> api.loadByCountry("United States")
                else -> api.loadByCountry(country)
            }
        }
    }

    LaunchedEffect(Unit) {
        podcastPrefs.edit().remove("restore_podcasts_tab").apply()
        if (resumeLastOnStartup) {
            recentStations.firstOrNull()?.let { lastStation ->
                current = lastStation
                player.play(lastStation, recentStations)
            }
        }
        refresh("")

    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var showExitDialog by remember { mutableStateOf(false) }
    BackHandler {
        when {
            showExitDialog -> showExitDialog = false
            drawerState.isOpen -> scope.launch { drawerState.close() }
            playerExpanded -> playerExpanded = false
            artistsTab && selectedArtistName != null -> {
                selectedArtistName = null
                stations = emptyList()
                loading = false
                error = null
                keyboardController?.hide()
            }
            podcastsTab || favouriteTab || artistsTab || openMusicTab || worldTourTab || recentTab || settingsTab || localRadioTab -> {
                val returningFromArtists = artistsTab
                podcastsTab = false
                favouriteTab = false
                artistsTab = false
                worldTourTab = false
                recentTab = false
                settingsTab = false
                localRadioTab = false
                artistRadioSearch = false
                query = ""
                if (returningFromArtists) refresh("")
            }
            else -> showExitDialog = true
        }
    }
    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Exit Radioverse?") },
            text = { Text("Your radio or podcast will keep playing in the background.") },
            confirmButton = {
                TextButton(onClick = {
                    showExitDialog = false
                    (context as? ComponentActivity)?.finish()
                }) { Text("EXIT", color = Neon) }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) { Text("STAY", color = Neon) }
            },
            containerColor = CardBlue,
            titleContentColor = Color.White,
            textContentColor = Color.LightGray
        )
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = Neon, background = Midnight, surface = CardBlue)) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(drawerContainerColor = CardBlue) {
                    Spacer(Modifier.height(28.dp))
                    Row(modifier = Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(painter = painterResource(R.drawable.radioverse_mark), contentDescription = "RADIOVERSE logo", modifier = Modifier.size(42.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("RADIOVERSE", color = Neon, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    }
                    Text("THE WORLD IS ON AIR", modifier = Modifier.padding(start = 20.dp, top = 4.dp, bottom = 20.dp), color = Color.LightGray, fontSize = 10.sp, letterSpacing = 2.sp)
                    NavigationDrawerItem(label = { Text("Explore") }, selected = !podcastsTab && !favouriteTab && !worldTourTab && !artistsTab && !localRadioTab && !recentTab && !settingsTab, onClick = { podcastsTab = false; favouriteTab = false; artistsTab = false; artistRadioSearch = false; worldTourTab = false; localRadioTab = false; settingsTab = false; recentTab = false; scope.launch { drawerState.close() } }, icon = { Icon(Icons.Default.Public, null) })
                    NavigationDrawerItem(label = { Text("Artists & Composers") }, selected = artistsTab, onClick = { podcastsTab = false; openMusicTab = false; artistsTab = true; favouriteTab = false; worldTourTab = false; localRadioTab = false; recentTab = false; settingsTab = false; artistQuery = ""; artistComposerCategory = "Artists"; selectedArtistName = null; stations = emptyList(); loading = false; error = null; scope.launch { drawerState.close() } }, icon = { Icon(Icons.Default.MusicNote, null) })
                    NavigationDrawerItem(label = { Text("Podcasts") }, selected = podcastsTab, onClick = { podcastsTab = true; artistsTab = false; favouriteTab = false; worldTourTab = false; localRadioTab = false; recentTab = false; settingsTab = false; query = ""; stations = emptyList(); loading = false; scope.launch { drawerState.close() } }, icon = { Icon(Icons.Default.Podcasts, null) })
                    NavigationDrawerItem(label = { Text("Local Radio") }, selected = localRadioTab, onClick = { podcastsTab = false; artistsTab = false; startLocalRadio(); scope.launch { drawerState.close() } }, icon = { Icon(Icons.Default.LocationOn, null) })
                    NavigationDrawerItem(label = { Text("World Tour") }, selected = worldTourTab, onClick = { podcastsTab = false; artistsTab = false; worldTourTab = true; favouriteTab = false; localRadioTab = false; recentTab = false; settingsTab = false; query = ""; scope.launch { drawerState.close() } }, icon = { Icon(Icons.Default.Explore, null) })
                    NavigationDrawerItem(label = { Text("Favourites") }, selected = favouriteTab, onClick = { podcastsTab = false; artistsTab = false; favouriteTab = true; worldTourTab = false; localRadioTab = false; recentTab = false; settingsTab = false; stations = favouriteStations; loading = false; scope.launch { drawerState.close() } }, icon = { Icon(Icons.Default.Favorite, null) })
                    NavigationDrawerItem(label = { Text("Recently played") }, selected = recentTab, onClick = { podcastsTab = false; artistsTab = false; recentTab = true; favouriteTab = false; worldTourTab = false; localRadioTab = false; settingsTab = false; stations = recentStations; loading = false; scope.launch { drawerState.close() } }, icon = { Icon(Icons.Default.History, null) })
                    NavigationDrawerItem(label = { Text("Settings") }, selected = settingsTab, onClick = { podcastsTab = false; artistsTab = false; settingsTab = true; favouriteTab = false; recentTab = false; worldTourTab = false; localRadioTab = false; scope.launch { drawerState.close() } }, icon = { Icon(Icons.Default.Settings, null) })
                }
            }
        ) {
        Scaffold(containerColor = Midnight) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                        Icon(Icons.Default.Menu, contentDescription = "Open navigation menu", tint = Neon)
                    }
                    Spacer(Modifier.width(4.dp))
                    Image(painter = painterResource(R.drawable.radioverse_mark), contentDescription = "RADIOVERSE logo", modifier = Modifier.size(42.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("RADIOVERSE", color = Neon, fontSize = 21.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                }
                if (!settingsTab && !worldTourTab && !favouriteTab && !recentTab && !localRadioTab && !artistsTab && !podcastsTab && current == null) {
                    recentStations.firstOrNull()?.let { lastStation ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = CardBlue),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, tint = Neon, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("LAST STATION PLAYED", color = Neon, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    Text(lastStation.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                                TextButton(onClick = {
                                    current = lastStation
                                    playbackError = null
                                    player.play(lastStation, recentStations)
                                }) { Text("RESUME", color = Neon, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
                if (podcastsTab) {
                    PodcastBrowser(
                        player = player,
                        isPlaying = isPlaying,
                        currentMediaItemId = activeMediaItemId,
                        context = context
                    )
                } else {
                if (settingsTab) {
                    Text("SETTINGS", color = Neon, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(Modifier.height(14.dp))
                    Text("Playback", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("RADIOVERSE automatically tries an alternate stream when a station's main stream fails.", color = Color.LightGray, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Resume last station on startup", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Automatically start the station you last listened to when RADIOVERSE opens.", color = Color.LightGray, fontSize = 12.sp)
                        }
                        Switch(
                            checked = resumeLastOnStartup,
                            onCheckedChange = {
                                resumeLastOnStartup = it
                                playbackPrefs.edit().putBoolean("resume_last_station", it).apply()
                            }
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("Notifications", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Manage RADIOVERSE notification permission in Android settings.", color = Color.LightGray, fontSize = 13.sp)
                    TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }) { Text("Open notification settings") }
                    Text("About RADIOVERSE", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    val appVersion = try { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0" } catch (_: Exception) { "1.0" }
                    Text("Version $appVersion", color = Color.LightGray, fontSize = 13.sp)
                    Text("THE WORLD IS ON AIR", color = Neon, fontSize = 12.sp, letterSpacing = 2.sp)
                } else if (christmasCategoryActive && !worldTourTab && !favouriteTab && !recentTab) {
                    Spacer(Modifier.height(5.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { chooseGenre("christmas") },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF102B50))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🎄", fontSize = 30.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("CHRISTMAS RADIO", color = Color(0xFFFFD66B), fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                Text("Festive stations worldwide", color = Color.White, fontSize = 10.sp)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = "Open Christmas radio", tint = Neon)
                        }
                    }
                }
                Spacer(Modifier.height(7.dp))
                if (openMusicTab) {
                    Text("OPEN MUSIC RADIO", color = Neon, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("Creative Commons and public-domain music streams.", color = Color.LightGray, fontSize = 12.sp)
                    Text("Track licensing is described by the station provider; conditions may apply.", color = Color.LightGray, fontSize = 10.sp)
                    Spacer(Modifier.height(6.dp))
                }
                if (artistsTab) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("ARTISTS & COMPOSERS", color = Neon, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Spacer(Modifier.weight(1f))
                        if (selectedArtistName != null) TextButton(onClick = { selectedArtistName = null; stations = emptyList(); loading = false; error = null }) { Text("BACK TO LIST", color = Neon) }
                    }
                    if (selectedArtistName == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Artists", "Movie Composers").forEach { category ->
                                FilterChip(
                                    selected = artistComposerCategory == category,
                                    onClick = { artistComposerCategory = category; artistQuery = ""; selectedArtistName = null; artistRadioSearch = false; stations = emptyList(); loading = false; error = null },
                                    label = { Text(category) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Neon,
                                        selectedLabelColor = Midnight,
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                    Text(selectedArtistName?.let { if (artistComposerCategory == "Artists") "Stations featuring $it" else "Soundtrack stations featuring music by $it" } ?: if (artistComposerCategory == "Artists") "Singers and bands • artist-focused radio" else "Explore radio stations playing film scores and soundtrack music", color = Color.LightGray, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                }
                if (worldTourTab) {
                    Text("WORLD TOUR", color = Neon, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Search countries or stations") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        trailingIcon = {
                            IconButton(onClick = {
                                val term = query.trim()
                                val match = countries.firstOrNull { it.equals(term, ignoreCase = true) }
                                    ?: countries.firstOrNull { it.startsWith(term, ignoreCase = true) }
                                if (term.isNotBlank() && match != null) chooseCountry(match)
                                else if (term.isNotBlank()) refresh(term)
                            }) { Icon(Icons.Default.ArrowForward, "Search world tour") }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Neon,
                            unfocusedBorderColor = CardBlue,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (!takeMeLoading) {
                                takeMeLoading = true
                                takeMeTransitionStation = null
                                announceTakeMePlaying = true
                                runLoad {
                                    val picks = api.load("")
                                    if (picks.isNotEmpty()) {
                                        val chosen = picks.random()
                                        randomDestination = chosen.country.ifBlank { "Country unavailable" }
                                        randomStationName = chosen.name
                                        current = chosen
                                        takeMeTransitionStation = chosen
                                        recentStations = (listOf(chosen) + recentStations.filterNot { it.id == chosen.id }).take(20)
                                        libraryPrefs.edit().putString("recent", encodeStations(recentStations)).apply()
                                        playbackError = null
                                        currentArtist = ""
                                        currentTrackTitle = ""
                                        currentYear = ""
                                        chosen.country.takeIf { it.isNotBlank() }?.let { country ->
                                            visitedCountries = visitedCountries + country
                                            passportPrefs.edit().putStringSet("visited", visitedCountries).apply()
                                        }
                                        player.play(chosen, picks)
                                    } else {
                                        takeMeLoading = false
                                        announceTakeMePlaying = false
                                        Toast.makeText(context, "Couldn't find a station just now. Try again.", Toast.LENGTH_SHORT).show()
                                    }
                                    picks
                                }
                            }
                        },
                        enabled = !takeMeLoading,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Neon, contentColor = Midnight, disabledContainerColor = CardBlue, disabledContentColor = Neon)
                    ) {
                        if (takeMeLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Neon, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("FINDING YOUR NEXT STOP…", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.Shuffle, null)
                            Spacer(Modifier.width(8.dp))
                            Text("TAKE ME SOMEWHERE", fontWeight = FontWeight.Bold)
                        }
                    }
                    randomDestination?.let { destination ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = CardBlue),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text("YOUR RANDOM DESTINATION", color = Neon, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                                Text(destination, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                randomStationName?.let { Text(it, color = Color.LightGray, fontSize = 12.sp, maxLines = 1) }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                        items(countries) { country ->
                            AssistChip(
                                onClick = { chooseCountry(country) },
                                label = { Text(country) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = if (selectedCountry == country) Neon else CardBlue,
                                    labelColor = if (selectedCountry == country) Midnight else Color.White
                                ),
                                border = if (selectedCountry == country) null else AssistChipDefaults.assistChipBorder(
                                    enabled = true,
                                    borderColor = Neon.copy(alpha = 0.35f)
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    val passportMilestones = listOf(5, 10, 25, 50, 100)
                    val nextPassportMilestone = passportMilestones.firstOrNull { it > visitedCountries.size }
                    val passportProgress = if (nextPassportMilestone == null) 1f else (visitedCountries.size.toFloat() / nextPassportMilestone).coerceIn(0f, 1f)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF102B50))
                    ) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CardMembership, contentDescription = null, tint = Neon, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("RADIO PASSPORT", color = Neon, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                Spacer(Modifier.weight(1f))
                                Text("${visitedCountries.size} COUNTRIES", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(8.dp))
                                TextButton(onClick = { passportExpanded = !passportExpanded }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                                    Text(if (passportExpanded) "HIDE" else "STAMPS", color = Neon, fontSize = 9.sp)
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (nextPassportMilestone == null) "WORLD EXPLORER" else "NEXT: ${nextPassportMilestone} COUNTRIES", color = Color.LightGray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.weight(1f))
                                Text("${(passportProgress * 100).toInt()}%", color = Neon, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(progress = passportProgress, modifier = Modifier.fillMaxWidth().height(5.dp), color = Neon, trackColor = Midnight)
                            if (passportExpanded) {
                                Spacer(Modifier.height(8.dp))
                                if (visitedCountries.isEmpty()) {
                                    Text("Choose a country and listen to a station to earn your first stamp.", color = Color.LightGray, fontSize = 10.sp)
                                } else {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                        items(visitedCountries.sorted()) { country ->
                                            Surface(
                                                modifier = Modifier.width(92.dp).height(64.dp).clickable { chooseCountry(country) },
                                                shape = RoundedCornerShape(9.dp),
                                                color = Midnight,
                                                border = androidx.compose.foundation.BorderStroke(1.dp, Neon.copy(alpha = 0.45f))
                                            ) {
                                                Column(Modifier.fillMaxSize().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                                    Icon(Icons.Default.Public, contentDescription = null, tint = Neon, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(country, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                                    Text("VISITED", color = Neon, fontSize = 7.sp, letterSpacing = 1.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (!settingsTab) {
                    OutlinedTextField(
                    value = when { localRadioTab -> localCity; openMusicTab -> openMusicQuery; artistsTab -> artistQuery; else -> query },
                    onValueChange = { value -> when { localRadioTab -> localCity = value; openMusicTab -> openMusicQuery = value; artistsTab -> artistQuery = value; else -> query = value } },
                    modifier = Modifier.fillMaxWidth().height(53.dp),
                    singleLine = true,
                    placeholder = { Text(when { localRadioTab -> "Enter town or city"; openMusicTab -> "Search open music stations"; artistsTab -> if (artistComposerCategory == "Artists") "Search artists" else "Search movie composers"; else -> "Search stations" }) },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        IconButton(onClick = {
                            when { localRadioTab -> searchLocalCity(localCity); openMusicTab -> Unit; artistsTab -> { artistQuery = artistQuery.trim(); selectedArtistName = null; keyboardController?.hide() }; else -> refresh(query) }
                        }) {
                            Icon(Icons.Default.ArrowForward, if (localRadioTab) "Search town or city" else if (artistsTab) "Search artists and composers" else "Search stations")
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            when {
                                localRadioTab -> searchLocalCity(localCity)
                                openMusicTab -> keyboardController?.hide()
                                artistsTab -> { artistQuery = artistQuery.trim(); selectedArtistName = null; keyboardController?.hide() }
                                else -> refresh(query)
                            }
                        },
                        onDone = {
                            when {
                                localRadioTab -> searchLocalCity(localCity)
                                openMusicTab -> keyboardController?.hide()
                                artistsTab -> { artistQuery = artistQuery.trim(); selectedArtistName = null; keyboardController?.hide() }
                                else -> refresh(query)
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Neon,
                        unfocusedBorderColor = CardBlue,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
                }
                if (localRadioTab) {
                    Text("LOCAL RADIO", color = Neon, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Text(localMessage, color = Color.LightGray, fontSize = 12.sp)

                }
                if (!worldTourTab && !settingsTab && !recentTab && !localRadioTab && !artistsTab && !openMusicTab) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Popular", "Genre", "Country", "Local Stations").forEach { mode ->
                        FilterChip(
                            selected = if (mode == "Local Stations") localRadioTab else browseMode == mode,
                            onClick = {
                                if (mode == "Local Stations") {
                                    startLocalRadio()
                                } else {
                                    favouriteTab = false
                                    localRadioTab = false
                                    browseMode = mode
                                    query = ""
                                    selectedGenre = null
                                    selectedCountry = null
                                    if (mode == "Popular") refresh("")
                                }
                            },
                            label = { Text(mode) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Neon,
                                selectedLabelColor = Midnight,
                                labelColor = Color.White
                            )
                        )
                    }
                }

                if (browseMode == "Genre") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Music", "Radio").forEach { group ->
                            FilterChip(selected = genreGroup == group, onClick = { genreGroup = group; selectedGenre = null }, label = { Text(group) })
                        }
                    }
                    Text(if (genreGroup == "Music") "MUSIC GENRES" else "RADIO CATEGORIES", color = Neon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    val displayedCategories = if (genreGroup == "Music") musicGenres else radioCategories
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(displayedCategories) { genre ->
                            AssistChip(
                                onClick = { if (genre == "Local Radio") startLocalRadio() else chooseGenre(genreTags[genre] ?: genre.lowercase()) },
                                label = { Text(genre) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = if (selectedGenre == (genreTags[genre] ?: genre.lowercase())) Neon else CardBlue,
                                    labelColor = if (selectedGenre == (genreTags[genre] ?: genre.lowercase())) Midnight else Color.White
                                )
                            )
                        }
                    }
                } else if (browseMode == "Country") {
                    Text("CHOOSE A COUNTRY", color = Neon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(countries) { country ->
                            AssistChip(
                                onClick = { chooseCountry(country) },
                                label = { Text(country) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = if (selectedCountry == country) Neon else CardBlue,
                                    labelColor = if (selectedCountry == country) Midnight else Color.White
                                ),
                                border = if (selectedCountry == country) null else AssistChipDefaults.assistChipBorder(
                                    enabled = true,
                                    borderColor = Neon.copy(alpha = 0.35f)
                                )
                            )
                        }
                    }
                }

                }
                Spacer(Modifier.height(6.dp))
                Text(
                    when {
                        openMusicTab -> "FREE-LICENSED MUSIC STREAMS"
                        artistsTab -> when {
                            selectedArtistName != null -> if (artistComposerCategory == "Artists") "ARTIST RADIO STATIONS" else "SOUNDTRACK STATIONS"
                            artistRadioSearch -> if (artistComposerCategory == "Artists") "ARTIST RADIO MATCHES" else "MOVIE COMPOSER STATIONS"
                            artistComposerCategory == "Movie Composers" -> "BROWSE MOVIE COMPOSERS"
                            else -> "BROWSE ARTISTS"
                        }
                        localRadioTab -> "STATIONS NEAR YOU"
                        worldTourTab -> "WORLD TOUR DESTINATIONS"
                        favouriteTab -> "YOUR FAVOURITES"
                        recentTab -> "RECENTLY PLAYED"
                        selectedGenre != null -> "STATIONS: ${selectedGenre!!.uppercase()}"
                        selectedCountry != null -> "STATIONS IN ${selectedCountry!!.uppercase()}"
                        artistRadioSearch -> "ARTIST RADIO MATCHES"
                        browseMode == "Search" -> "SEARCH RESULTS"
                        else -> "POPULAR AROUND THE WORLD"
                    },
                    color = Neon, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp
                )

                when {
                    settingsTab -> Spacer(Modifier.weight(1f))
                    loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Neon)
                    }
                    error != null -> Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                        Text(error ?: "Something went wrong", color = Color.LightGray)
                        TextButton(onClick = { refresh() }) { Text("Try again") }
                    }
                    else -> {
                        val visible = (when {
                            artistsTab && selectedArtistName == null -> (if (artistComposerCategory == "Artists") artistRadioCatalogue else movieComposerCatalogue).filter { artistQuery.isBlank() || it.contains(artistQuery.trim(), ignoreCase = true) }.map { name ->
                                RadioStation("artist-catalogue:" + name.lowercase(Locale.ROOT), name, if (artistComposerCategory == "Artists") "Artist" else "Movie Composer", if (artistComposerCategory == "Artists") "Dedicated artist radio • tap to find streams" else "Movie composer radio • tap to find streams", "")
                            }
                            openMusicTab -> openMusicStations.filter { openMusicQuery.isBlank() || it.name.contains(openMusicQuery, ignoreCase = true) || it.tags.contains(openMusicQuery, ignoreCase = true) }
                            favouriteTab -> favouriteStations
                            recentTab -> recentStations
                            else -> stations
                        })
                        LazyColumn(
                            Modifier.weight(1f),
                            contentPadding = PaddingValues(start = 0.dp, top = 5.dp, end = 0.dp, bottom = if (current != null) 92.dp else 12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (visible.isEmpty()) {
                                item {
                                    Text(
                                        if (artistsTab && selectedArtistName != null && artistComposerCategory == "Movie Composers") "No soundtrack stations are available right now. Try another composer."
                                        else if (artistsTab && selectedArtistName != null) "No dedicated live streams were found for $selectedArtistName. Try another artist."
                                        else if (artistsTab) "No names match that search."
                                        else "No stations found.",
                                        color = Color.LightGray, fontSize = 13.sp,
                                        modifier = Modifier.fillMaxWidth().padding(18.dp)
                                    )
                                }
                            }
                            items(visible, key = { it.id }) { station ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .background(
                                            if (current?.id == station.id) Color(0xFF123B5B) else CardBlue,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            if (artistsTab && selectedArtistName == null) {
                                                selectedArtistName = station.name
                                                runLoad {
                                                    if (artistComposerCategory == "Movie Composers") {
                                                        api.loadMovieComposerStations(station.name)
                                                    } else {
                                                        api.loadArtistStations(station.name)
                                                    }
                                                }
                                            } else {
                                                current = station
                                                recentStations = (listOf(station) + recentStations.filterNot { it.id == station.id }).take(20)
                                                libraryPrefs.edit().putString("recent", encodeStations(recentStations)).apply()
                                                if (favouriteTab || recentTab) { favouriteTab = false; recentTab = false; settingsTab = false }
                                                playbackError = null
                                                currentArtist = ""
                                                currentTrackTitle = ""
                                                currentYear = ""
                                                station.country.takeIf { it.isNotBlank() }?.let { country ->
                                                    visitedCountries = visitedCountries + country
                                                    passportPrefs.edit().putStringSet("visited", visitedCountries).apply()
                                                }
                                                player.play(station, visible)
                                            }
                                        }
                                        .padding(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.size(42.dp).background(Midnight, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (artistsTab && selectedArtistName == null) Icon(Icons.Default.Person, null, tint = Neon)
                                        else {
                                            val artworkUrl = stationArtworkUrl(station)
                                            if (artworkUrl.isNotBlank()) AsyncImage(model = artworkUrl, contentDescription = "${station.name} logo", modifier = Modifier.fillMaxSize().padding(3.dp))
                                            else Icon(Icons.Default.Radio, null, tint = Neon)
                                        }
                                    }
                                    Spacer(Modifier.width(9.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(station.name, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        Text(
                                            if (artistsTab && selectedArtistName == null) if (artistComposerCategory == "Movie Composers") "Tap to explore soundtrack stations" else "Tap to find dedicated radio streams"
                                            else listOf(station.country, if (station.bitrate > 0) "${station.bitrate} kbps" else "", station.codec.uppercase(), if (station.lastCheckOk) "Directory OK" else "Not recently verified").filter { it.isNotBlank() }.joinToString(" • "),
                                            color = Color.LightGray, fontSize = 11.sp, maxLines = 1
                                        )
                                    }
                                    if (current?.id == station.id) {
                                        LiveWaveform(isPlaying = isPlaying, modifier = Modifier.size(25.dp))
                                    }
                                    if (!(artistsTab && selectedArtistName == null)) IconButton(onClick = {
                                        val shareText = buildString {
                                            append("I'm recommending ")
                                            append(station.name)
                                            if (station.country.isNotBlank()) append(" from " + station.country)
                                            append(" on RADIOVERSE — THE WORLD IS ON AIR.\n\nListen here: ")
                                            append(station.streamUrl)
                                        }
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "RADIOVERSE station recommendation: " + station.name)
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share this station"))
                                    }) {
                                        Icon(Icons.Default.Share, "Share station", tint = Neon)
                                    }
                                    if (!(artistsTab && selectedArtistName == null)) IconButton(onClick = {
                                        if (station.id in favourites) {
                                            favourites = favourites - station.id
                                            favouriteStations = favouriteStations.filterNot { it.id == station.id }
                                        } else {
                                            favourites = favourites + station.id
                                            favouriteStations = favouriteStations.filterNot { it.id == station.id } + station
                                        }
                                        libraryPrefs.edit().putString("favourites", encodeStations(favouriteStations)).apply()
                                    }) {
                                        Icon(
                                            if (station.id in favourites) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            null, tint = Neon
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                }
                AnimatedVisibility(
                    visible = takeMeTransitionStation != null,
                    enter = fadeIn(animationSpec = tween(180)) + slideInVertically(initialOffsetY = { -it / 3 }, animationSpec = tween(240)),
                    exit = fadeOut(animationSpec = tween(160))
                ) {
                    takeMeTransitionStation?.let { destination ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF123B5B)),
                            shape = RoundedCornerShape(13.dp)
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Public, contentDescription = null, tint = Neon)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(if (isPlaying) "YOU\u0027RE CONNECTED" else "TUNING IN TO YOUR NEXT STOP", color = Neon, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                    Text(destination.country.ifBlank { "Somewhere in the world" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                                    Text(destination.name, color = Color.LightGray, fontSize = 11.sp, maxLines = 1)
                                }
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Neon, strokeWidth = 2.dp)
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    visible = current != null,
                    enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(320)) + fadeIn(animationSpec = tween(260)),
                    exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(180)) + fadeOut(animationSpec = tween(150))
                ) {
                current?.let { station ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp, max = 66.dp)
                            .background(CardBlue, RoundedCornerShape(13.dp))
                            .clickable { playerExpanded = true }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val stationArtwork = stationArtworkUrl(station)
                        if (stationArtwork.isNotBlank()) {
                            AsyncImage(
                                model = stationArtwork,
                                contentDescription = "${station.name} artwork",
                                modifier = Modifier.size(42.dp).background(Midnight, RoundedCornerShape(7.dp))
                            )
                        } else {
                            Box(
                                Modifier.size(42.dp).background(Midnight, RoundedCornerShape(7.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Radio, contentDescription = null, tint = Neon, modifier = Modifier.size(25.dp))
                            }
                        }
                        Spacer(Modifier.width(9.dp))
                        LiveWaveform(isPlaying = isPlaying, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text(if (isPlaying) "RADIO PLAYING" else "RADIO PAUSED", color = Neon, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(station.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                            val trackLine = listOf(currentArtist, currentTrackTitle).filter { it.isNotBlank() }.joinToString(" — ")
                            val statusLine = playbackError?.takeIf { it.isNotBlank() } ?: trackLine.ifBlank { "Live radio" }
                            Text(
                                statusLine,
                                color = if (playbackError.isNullOrBlank()) Color.LightGray else Color(0xFFFF8A80),
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                        IconButton(onClick = { player.toggle() }, modifier = Modifier.size(40.dp)) {
                            Icon(if (isPlaying) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled, if (isPlaying) "Pause radio" else "Play radio", tint = Neon, modifier = Modifier.size(29.dp))
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                }
                }
                if (activePodcast && activePodcastTitle.isNotBlank()) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 58.dp, max = 66.dp)
                            .background(CardBlue, RoundedCornerShape(13.dp))
                            .clickable { podcastsTab = true; playerExpanded = false }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(model = activePodcastArtwork, contentDescription = activePodcastShow, modifier = Modifier.size(42.dp).background(Midnight, RoundedCornerShape(7.dp)))
                        Spacer(Modifier.width(9.dp))
                        LiveWaveform(isPlaying = isPlaying, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(activePodcastShow, color = Neon, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(activePodcastTitle, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            Text(if (isPlaying) "PODCAST PLAYING" else "PODCAST PAUSED", color = Color.LightGray, fontSize = 9.sp)
                        }
                        IconButton(onClick = { player.toggle() }, modifier = Modifier.size(40.dp)) {
                            Icon(if (isPlaying) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled, contentDescription = if (isPlaying) "Pause podcast" else "Play podcast", tint = Neon, modifier = Modifier.size(29.dp))
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                }
                if (playerExpanded) {
                    current?.let { station ->
                        Dialog(
                            onDismissRequest = { playerExpanded = false },
                            properties = DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            Surface(modifier = Modifier.fillMaxSize(), color = Midnight) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { playerExpanded = false }) {
                                            Icon(Icons.Default.ArrowBack, contentDescription = "Back to stations", tint = Neon)
                                        }
                                        Spacer(Modifier.weight(1f))
                                        Text("NOW PLAYING", color = Neon, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                                        Spacer(Modifier.weight(1f))
                                        Spacer(Modifier.width(48.dp))
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Box(
                                        modifier = Modifier.size(230.dp).background(CardBlue, RoundedCornerShape(28.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val artworkUrl = stationArtworkUrl(station)
                                        if (artworkUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = artworkUrl,
                                                contentDescription = "${station.name} station artwork",
                                                modifier = Modifier.fillMaxSize().padding(12.dp)
                                            )
                                        } else {
                                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = Neon, modifier = Modifier.size(112.dp))
                                        }
                                    }
                                    Spacer(Modifier.height(34.dp))
                                    Text(station.name, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        currentTrackTitle.ifBlank { "Waiting for song information…" },
                                        color = Neon, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 2
                                    )
                                    Text(currentArtist, color = Color.LightGray, fontSize = 15.sp, maxLines = 1)
                                    Text(currentYear, color = Color.LightGray, fontSize = 12.sp)
                                    TextButton(onClick = {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://tuneping.com")))
                                    }) {
                                        Text("Data by Tuneping", color = Color.LightGray, fontSize = 10.sp)
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        listOf(station.country, "LIVE RADIO").filter { it.isNotBlank() }.joinToString(" • "),
                                        color = Color.LightGray, fontSize = 12.sp, letterSpacing = 1.sp
                                    )
                                    Spacer(Modifier.height(18.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(onClick = {
                                            if (station.id in favourites) {
                                                favourites = favourites - station.id
                                                favouriteStations = favouriteStations.filterNot { it.id == station.id }
                                            } else {
                                                favourites = favourites + station.id
                                                favouriteStations = favouriteStations.filterNot { it.id == station.id } + station
                                            }
                                            libraryPrefs.edit().putString("favourites", encodeStations(favouriteStations)).apply()
                                        }) {
                                            Icon(
                                                if (station.id in favourites) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                contentDescription = null,
                                                tint = Neon
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (station.id in favourites) "SAVED" else "FAVOURITE")
                                        }
                                        OutlinedButton(onClick = {
                                            val shareText = buildString {
                                                append("I'm listening to ")
                                                append(station.name)
                                                if (station.country.isNotBlank()) append(" from " + station.country)
                                                append(" on RADIOVERSE — THE WORLD IS ON AIR.\\n\\nListen here: ")
                                                append(station.streamUrl)
                                            }
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "Listen to " + station.name)
                                                putExtra(Intent.EXTRA_TEXT, shareText)
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share what you're listening to"))
                                        }) {
                                            Icon(Icons.Default.Share, null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("SHARE")
                                        }
                                    }
                                    playbackError?.takeIf { it.isNotBlank() }?.let {
                                        Spacer(Modifier.height(12.dp))
                                        Text(it, color = Color(0xFFFF8A80), fontSize = 12.sp)
                                    }
                                    Spacer(Modifier.weight(1f))
                                    IconButton(onClick = { player.toggle() }, modifier = Modifier.size(76.dp)) {
                                        Icon(if (isPlaying) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled, contentDescription = if (isPlaying) "Pause" else "Play", tint = Neon, modifier = Modifier.size(68.dp))
                                    }
                                    Spacer(Modifier.height(32.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}



private fun formatPodcastTime(milliseconds: Long): String {
    val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(seconds / 60L, seconds % 60L)
}

@Composable
private fun LiveWaveform(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "radioverse-live-wave")
    val heights = listOf(7f, 15f, 22f, 13f, 8f).mapIndexed { index, target ->
        transition.animateFloat(
            initialValue = 5f,
            targetValue = target,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 380 + index * 95),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wave-bar-$index"
        )
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        heights.forEach { animatedHeight ->
            Box(
                Modifier
                    .width(3.dp)
                    .height((if (isPlaying) animatedHeight.value else 5f).dp)
                    .background(Neon, RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
private fun PodcastBrowser(
    player: RadioPlayer,
    isPlaying: Boolean,
    currentMediaItemId: String?,
    context: android.content.Context
) {
    val scope = rememberCoroutineScope()
    val catalog = remember { PodcastCatalog() }
    val prefs = remember { context.getSharedPreferences("radioverse_podcasts", android.content.Context.MODE_PRIVATE) }
    val savedStore = remember { PodcastSavedStore(context.applicationContext) }
    // One-time migration: copy any full podcast records from the previous preferences store.
    LaunchedEffect(Unit) {
        if (savedStore.all().isEmpty()) {
            val legacy = prefs.getStringSet("favourite_show_records", emptySet()).orEmpty().mapNotNull { raw ->
                runCatching {
                    JSONObject(raw).let { o -> PodcastShow(
                        o.getString("id"), o.getString("title"), o.getString("publisher"),
                        o.getString("artworkUrl"), o.getString("feedUrl"), o.getString("country")
                    ) }
                }.getOrNull()
            }
            if (legacy.isNotEmpty()) savedStore.replaceAll(legacy)
        }
    }
    var country by remember { mutableStateOf(PodcastCatalog.countries.first()) }
    var category by remember { mutableStateOf(PodcastCatalog.categories.first()) }
    var featured by remember { mutableStateOf("categories") }
    var shows by remember { mutableStateOf<List<PodcastShow>>(emptyList()) }
    val showsListState = rememberLazyListState()
    var selectedShow by remember { mutableStateOf<PodcastShow?>(null) }
    var episodes by remember { mutableStateOf<List<PodcastEpisode>>(emptyList()) }
    var savedShows by remember { mutableStateOf(savedStore.all()) }
    var favourites by remember { mutableStateOf(savedShows.map { it.id }.toSet() + (prefs.getStringSet("favourite_shows", emptySet()) ?: emptySet())) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var playingEpisode by remember { mutableStateOf<PodcastEpisode?>(null) }
    var showFavourites by remember { mutableStateOf(false) }
    BackHandler(enabled = selectedShow != null || showFavourites) {
        if (selectedShow != null) {
            selectedShow = null
            episodes = emptyList()
        } else {
            showFavourites = false
        }
    }
    var playbackPosition by remember { mutableStateOf(0L) }
    var playbackDuration by remember { mutableStateOf(0L) }
    var buffering by remember { mutableStateOf(false) }
    var favouriteEpisodeRecords by remember { mutableStateOf(prefs.getStringSet("favourite_episodes", emptySet())?.toSet() ?: emptySet()) }
    val favouriteEpisodes = remember(favouriteEpisodeRecords) { favouriteEpisodeRecords.mapNotNull { raw -> runCatching { val o = JSONObject(raw); PodcastEpisode(o.getString("id"), o.getString("showId"), o.getString("showTitle"), o.getString("title"), o.optString("description"), o.getString("audioUrl"), o.optString("artworkUrl"), o.optString("published"), o.optString("duration"), o.optString("country")) }.getOrNull() } }
    LaunchedEffect(Unit) {
        // Always open the Podcasts discovery page when entering from the side menu.
        // Restore only the playing episode for the compact player; never auto-open its show.
        try {
            val savedEpisodeJson = prefs.getString("last_playing_episode", null)
            if (!savedEpisodeJson.isNullOrBlank()) {
                val e = JSONObject(savedEpisodeJson)
                playingEpisode = PodcastEpisode(
                    e.getString("id"), e.getString("showId"), e.getString("showTitle"),
                    e.getString("title"), e.optString("description"), e.getString("audioUrl"),
                    e.optString("artworkUrl"), e.optString("published"),
                    e.optString("duration"), e.optString("country")
                )
            }
            featured = "categories"
            selectedShow = null
            episodes = emptyList()
            showFavourites = false
            loading = true
            error = ""
            shows = catalog.findShows(country, category)
        } catch (e: Exception) {
            error = e.message ?: "Podcasts could not be loaded"
            shows = emptyList()
        } finally {
            loading = false
        }
    }
    LaunchedEffect(currentMediaItemId) {
        if (currentMediaItemId?.startsWith("episode:") != true) playingEpisode = null
    }
    val activePlayingEpisode = playingEpisode?.takeIf {
        currentMediaItemId?.startsWith("episode:") == true && it.id == currentMediaItemId
    }

    LaunchedEffect(activePlayingEpisode?.id) {
        while (activePlayingEpisode != null) {
            playbackPosition = player.currentPositionMs.coerceAtLeast(0L)
            playbackDuration = player.durationMs.coerceAtLeast(0L)
            buffering = player.isBuffering
            delay(500)
        }
    }
    fun loadShows() { featured = "categories"; selectedShow = null; episodes = emptyList(); showFavourites = false; loading = true; error = ""; scope.launch { try { shows = catalog.findShows(country, category) } catch (e: Exception) { error = e.message ?: "Podcasts could not be loaded"; shows = emptyList() }; loading = false } }
    fun loadFeatured(section: String) {
        featured = section; selectedShow = null; episodes = emptyList(); showFavourites = false
        loading = true; error = ""
        scope.launch {
            try {
                shows = when (section) {
                    "world" -> catalog.findWorldTop100()
                    "bbc" -> catalog.findBroadcasterShows("BBC")
                    "rte" -> catalog.findBroadcasterShows("RTÉ")
                    else -> catalog.findShows(country, category)
                }
            } catch (e: Exception) { error = e.message ?: "Podcasts could not be loaded"; shows = emptyList() }
            loading = false
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) { Text("PODCASTS", color = Neon, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp); Spacer(Modifier.weight(1f)); if (selectedShow != null) TextButton(onClick = { selectedShow = null; episodes = emptyList() }) { Text("BACK", color = Neon) } }
        Text("English-language podcasts", color = Color.LightGray, fontSize = 12.sp); Spacer(Modifier.height(8.dp))
        if (selectedShow == null && !showFavourites) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FilterChip(selected = featured == "world", onClick = { loadFeatured("world") }, label = { Text("🌍 WORLD TOP 100") }) }
                item { FilterChip(selected = featured == "bbc", onClick = { loadFeatured("bbc") }, label = { Text("BBC PODCASTS") }) }
                item { FilterChip(selected = featured == "rte", onClick = { loadFeatured("rte") }, label = { Text("RTÉ PODCASTS") }) }
                item { FilterChip(selected = featured == "categories", onClick = { loadShows() }, label = { Text("CATEGORIES") }) }
            }
            if (featured == "categories") {
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(PodcastCatalog.countries) { item -> FilterChip(selected = country == item, onClick = { country = item; loadShows() }, label = { Text(item.name) }) } }
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(PodcastCatalog.categories) { item -> FilterChip(selected = category == item, onClick = { category = item; loadShows() }, label = { Text(item.title) }) } }
            }
        }
        if (selectedShow != null) { Text(selectedShow!!.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2); Text(selectedShow!!.publisher + " • " + selectedShow!!.country, color = Color.LightGray, fontSize = 11.sp) } else if (showFavourites) Text("YOUR SAVED SHOWS", color = Neon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        if (loading) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Neon) }
        else if (error.isNotBlank()) Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) { Text(error, color = Color(0xFFFF8A80)); TextButton(onClick = { loadShows() }) { Text("TRY AGAIN", color = Neon) } }
        else if (selectedShow != null) LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { items(episodes, key = { it.id }) { episode -> Row(Modifier.fillMaxWidth().background(CardBlue, RoundedCornerShape(12.dp)).clickable {
                    playingEpisode = episode
                    val show = selectedShow
                    if (show != null) {
                        prefs.edit()
                            .putString("last_playing_show", JSONObject().apply {
                                put("id", show.id); put("title", show.title); put("publisher", show.publisher)
                                put("artworkUrl", show.artworkUrl); put("feedUrl", show.feedUrl); put("country", show.country)
                            }.toString())
                            .putString("last_playing_episode", JSONObject().apply {
                                put("id", episode.id); put("showId", episode.showId); put("showTitle", episode.showTitle)
                                put("title", episode.title); put("description", episode.description); put("audioUrl", episode.audioUrl)
                                put("artworkUrl", episode.artworkUrl); put("published", episode.published)
                                put("duration", episode.duration); put("country", episode.country)
                            }.toString()).apply()
                    }
                    player.playPodcast(episode)
                }.padding(11.dp), verticalAlignment = Alignment.CenterVertically) { if (activePlayingEpisode?.id == episode.id && isPlaying) LiveWaveform(isPlaying = true, modifier = Modifier.size(28.dp)) else Icon(Icons.Default.PlayCircleFilled, null, tint = Neon, modifier = Modifier.size(28.dp)); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { if (activePlayingEpisode?.id == episode.id && isPlaying) Text("NOW PLAYING", color = Neon, fontSize = 9.sp, fontWeight = FontWeight.Bold); Text(episode.title, color = if (activePlayingEpisode?.id == episode.id && isPlaying) Neon else Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2); Text(listOf(episode.published, episode.duration).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { episode.showTitle }, color = Color.LightGray, fontSize = 10.sp, maxLines = 1) } } }; if (episodes.isEmpty()) item { Text("No playable episodes were found in this feed.", color = Color.LightGray, fontSize = 12.sp) } }
        else { val displayed = if (showFavourites) savedShows else shows; LazyColumn(state = showsListState, modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { items(displayed, key = { it.id }) { show -> Row(Modifier.fillMaxWidth().background(CardBlue, RoundedCornerShape(13.dp)).clickable { selectedShow = show; loading = true; scope.launch { try { episodes = catalog.loadEpisodes(show); error = "" } catch (e: Exception) { error = e.message ?: "Episodes could not be loaded" }; loading = false } }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) { AsyncImage(model = show.artworkUrl, contentDescription = show.title, modifier = Modifier.size(54.dp).background(Midnight, RoundedCornerShape(8.dp))); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(show.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2); Text(show.publisher + " • " + show.country, color = Color.LightGray, fontSize = 10.sp, maxLines = 1) } } }; if (showFavourites) { item { Text("FAVOURITE EPISODES", color = Neon, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }; items(favouriteEpisodes, key = { "episode:" + it.id }) { episode -> Row(Modifier.fillMaxWidth().background(CardBlue, RoundedCornerShape(12.dp)).clickable { playingEpisode = episode; player.playPodcast(episode) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(42.dp)) { AsyncImage(model = episode.artworkUrl, contentDescription = episode.showTitle, modifier = Modifier.fillMaxSize().background(Midnight, RoundedCornerShape(7.dp))); if (buffering) CircularProgressIndicator(color = Neon, strokeWidth = 2.dp, modifier = Modifier.size(19.dp).align(Alignment.Center)) }; Spacer(Modifier.width(9.dp)); Column(Modifier.weight(1f)) { Text(episode.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2); Text(episode.showTitle, color = Color.LightGray, fontSize = 10.sp, maxLines = 1) }; Icon(Icons.Default.PlayArrow, null, tint = Neon) } }; if (displayed.isEmpty() && favouriteEpisodes.isEmpty()) item { Text("No saved shows or episodes yet.", color = Color.LightGray, fontSize = 12.sp) } } else if (displayed.isEmpty()) item { Text("No shows found. Try another country or category.", color = Color.LightGray, fontSize = 12.sp) } } }
        activePlayingEpisode?.let { episode ->
            Row(Modifier.fillMaxWidth().background(Color(0xFF123B5B), RoundedCornerShape(12.dp)).padding(horizontal = 9.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(model = episode.artworkUrl, contentDescription = episode.showTitle, modifier = Modifier.size(42.dp).background(Midnight, RoundedCornerShape(7.dp)))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    Text(episode.showTitle, color = Neon, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(episode.title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    if (buffering) Text("BUFFERING…", color = Neon, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    if (playbackDuration > 0L) {
                        LinearProgressIndicator(progress = (playbackPosition.toFloat() / playbackDuration.toFloat()).coerceIn(0f, 1f), modifier = Modifier.fillMaxWidth().height(3.dp), color = Neon, trackColor = Color(0xFF36516D))
                        Text(formatPodcastTime(playbackPosition) + " / " + formatPodcastTime(playbackDuration), color = Color.LightGray, fontSize = 9.sp)
                    } else Text(if (isPlaying) "PODCAST PLAYING" else "PODCAST PAUSED", color = Color.LightGray, fontSize = 9.sp)
                }
                IconButton(onClick = { player.toggle() }, modifier = Modifier.size(40.dp)) {
                    Icon(if (isPlaying) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled, contentDescription = if (isPlaying) "Pause podcast" else "Play podcast", tint = Neon, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}
