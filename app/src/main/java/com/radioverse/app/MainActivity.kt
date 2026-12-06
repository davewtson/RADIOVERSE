package com.radioverse.app

import android.os.Bundle
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import java.time.LocalDate

private val Midnight = Color(0xFF071426)
private val CardBlue = Color(0xFF10243D)
private val Neon = Color(0xFF24B8FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
        val player = RadioPlayer(this)
        setContent { RadioverseScreen(RadioBrowserApi(), player) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioverseScreen(api: RadioBrowserApi, player: RadioPlayer) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val passportPrefs = remember { context.getSharedPreferences("radioverse_passport", android.content.Context.MODE_PRIVATE) }
    var visitedCountries by remember { mutableStateOf(passportPrefs.getStringSet("visited", emptySet())?.toSet() ?: emptySet()) }
    var query by remember { mutableStateOf("") }
    var stations by remember { mutableStateOf<List<RadioStation>>(emptyList()) }
    var current by remember { mutableStateOf<RadioStation?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var currentArtist by remember { mutableStateOf("") }
    var currentYear by remember { mutableStateOf("") }

    SideEffect {
        player.onError = { message -> playbackError = message }
        player.onTrackInfo = { artist, year -> currentArtist = artist; currentYear = year }
    }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var favourites by remember { mutableStateOf(setOf<String>()) }
    var favouriteTab by remember { mutableStateOf(false) }
    var worldTourTab by remember { mutableStateOf(false) }
    var browseMode by remember { mutableStateOf("Popular") }
    var genreGroup by remember { mutableStateOf("Music") }
    val christmasCategoryActive = LocalDate.now() <= LocalDate.of(2027, 1, 1)
    val musicGenres = (if (christmasCategoryActive) listOf("Christmas") else emptyList()) + listOf("Blues", "Classic Rock", "Jazz", "Country", "Pop", "Metal", "Soul", "Reggae", "Dance / EDM", "Hip-Hop / Rap", "Classical", "Folk", "R&B", "Indie", "Alternative", "Disco", "Oldies", "Easy Listening", "World Music", "Irish Traditional")
    val radioCategories = listOf("News", "Sports", "Talk Radio", "Comedy", "Podcasts", "Religious", "Local Radio")
    val genreTags = mapOf("Christmas" to "christmas", "Dance / EDM" to "electronic", "Hip-Hop / Rap" to "hip hop", "R&B" to "rnb", "Easy Listening" to "easy listening", "World Music" to "world", "Irish Traditional" to "irish", "Classic Rock" to "classic rock", "Talk Radio" to "talk", "Podcasts" to "podcast", "Local Radio" to "local")
    var countries by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var selectedCountry by remember { mutableStateOf<String?>(null) }

    fun runLoad(block: suspend () -> List<RadioStation>) {
        scope.launch {
            loading = true
            error = null
            try {
                stations = block()
            } catch (e: Exception) {
                error = e.message ?: "Unable to load stations"
            }
            loading = false
        }
    }

    fun refresh(term: String = query) {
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
        runLoad { api.loadByTag(genre) }
    }

    fun chooseCountry(country: String) {
        query = ""
        browseMode = "Country"
        selectedCountry = country
        selectedGenre = null
        runLoad { if (country.equals("Ireland", ignoreCase = true)) api.loadByCountryCode("ie") else api.loadByCountry(country) }
    }

    LaunchedEffect(Unit) {
        refresh("")
        try {
            countries = listOf("Ireland") + api.popularCountries().filterNot { it.equals("Ireland", ignoreCase = true) }
        } catch (_: Exception) {
            // The main station list remains usable if category lists are unavailable.
        }
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    MaterialTheme(colorScheme = darkColorScheme(primary = Neon, background = Midnight, surface = CardBlue)) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(drawerContainerColor = CardBlue) {
                    Spacer(Modifier.height(28.dp))
                    Text("RADIOVERSE", modifier = Modifier.padding(horizontal = 20.dp), color = Neon, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text("THE WORLD IS ON AIR", modifier = Modifier.padding(start = 20.dp, top = 4.dp, bottom = 20.dp), color = Color.LightGray, fontSize = 10.sp, letterSpacing = 2.sp)
                    NavigationDrawerItem(label = { Text("Explore") }, selected = !favouriteTab && !worldTourTab, onClick = { favouriteTab = false; worldTourTab = false; scope.launch { drawerState.close() } }, icon = { Icon(Icons.Default.Public, null) })
                    NavigationDrawerItem(label = { Text("World Tour") }, selected = worldTourTab, onClick = { worldTourTab = true; favouriteTab = false; scope.launch { drawerState.close() } }, icon = { Icon(Icons.Default.Explore, null) })
                    NavigationDrawerItem(label = { Text("Favourites") }, selected = favouriteTab, onClick = { favouriteTab = true; worldTourTab = false; scope.launch { drawerState.close() } }, icon = { Icon(Icons.Default.Favorite, null) })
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
                    Column {
                        Text("RADIOVERSE", color = Neon, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                        Text("THE WORLD IS ON AIR", color = Color.LightGray, fontSize = 10.sp, letterSpacing = 2.sp)
                    }
                }
                Text("THE WORLD IS ON AIR", color = Color.LightGray, fontSize = 11.sp, letterSpacing = 3.sp)
                if (christmasCategoryActive && !worldTourTab && !favouriteTab) {
                    Spacer(Modifier.height(12.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { chooseGenre("christmas") },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF102B50))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🎄", fontSize = 42.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("CHRISTMAS RADIO", color = Color(0xFFFFD66B), fontSize = 17.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                Text("Festive stations from around the world", color = Color.White, fontSize = 11.sp)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = "Open Christmas radio", tint = Neon)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                if (worldTourTab) {
                    Text("WORLD TOUR", color = Neon, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("The world is only one tap away.", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Pick a country and discover its radio stations — or let RADIOVERSE surprise you.", color = Color.LightGray, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    RadioGlobe(onCountrySelected = { chooseCountry(it) })
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            runLoad {
                                val picks = api.load("")
                                if (picks.isNotEmpty()) {
                                    val chosen = picks.random()
                                    current = chosen
                                    playbackError = null
                                    currentArtist = ""
                                    currentYear = ""
                                    chosen.country.takeIf { it.isNotBlank() }?.let { country ->
                                        visitedCountries = visitedCountries + country
                                        passportPrefs.edit().putStringSet("visited", visitedCountries).apply()
                                    }
                                    player.play(chosen)
                                }
                                picks
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Neon, contentColor = Midnight)
                    ) {
                        Icon(Icons.Default.Shuffle, null)
                        Spacer(Modifier.width(8.dp))
                        Text("TAKE ME SOMEWHERE", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("CHOOSE YOUR DESTINATION", color = Neon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(countries) { country ->
                            AssistChip(onClick = { chooseCountry(country) }, label = { Text(country) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CardMembership, contentDescription = null, tint = Neon)
                        Spacer(Modifier.width(8.dp))
                        Text("MY RADIO PASSPORT", color = Neon, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("${visitedCountries.size} countries", color = Color.LightGray, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    if (visitedCountries.isEmpty()) {
                        Text("Your passport is waiting for its first stamp. Tune in to a station to get started!", color = Color.LightGray, fontSize = 12.sp)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(visitedCountries.sorted()) { country ->
                                AssistChip(onClick = { chooseCountry(country) }, label = { Text("✓ $country") })
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("YOUR DESTINATION STATIONS", color = Neon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                } else {
                    OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search stations") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        IconButton(onClick = { refresh(query) }) {
                            Icon(Icons.Default.ArrowForward, "Search")
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Neon,
                        unfocusedBorderColor = CardBlue,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
                }
                if (!worldTourTab) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Popular", "Genre", "Country").forEach { mode ->
                        FilterChip(
                            selected = browseMode == mode,
                            onClick = {
                                favouriteTab = false
                                browseMode = mode
                                query = ""
                                selectedGenre = null
                                selectedCountry = null
                                if (mode == "Popular") refresh("")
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
                                onClick = { chooseGenre(genreTags[genre] ?: genre.lowercase()) },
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
                                )
                            )
                        }
                    }
                }

                }
                Spacer(Modifier.height(6.dp))
                Text(
                    when {
                        worldTourTab -> "WORLD TOUR DESTINATIONS"
                        favouriteTab -> "YOUR FAVOURITES"
                        selectedGenre != null -> "STATIONS: ${selectedGenre!!.uppercase()}"
                        selectedCountry != null -> "STATIONS IN ${selectedCountry!!.uppercase()}"
                        browseMode == "Search" -> "SEARCH RESULTS"
                        else -> "POPULAR AROUND THE WORLD"
                    },
                    color = Neon, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp
                )

                when {
                    loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Neon)
                    }
                    error != null -> Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                        Text(error ?: "Something went wrong", color = Color.LightGray)
                        TextButton(onClick = { refresh() }) { Text("Try again") }
                    }
                    else -> {
                        val visible = if (favouriteTab) stations.filter { it.id in favourites } else stations
                        LazyColumn(
                            Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(visible, key = { it.id }) { station ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .background(CardBlue, RoundedCornerShape(14.dp))
                                        .clickable {
                                            current = station
                                            playbackError = null
                                            currentArtist = ""
                                            currentYear = ""
                                            station.country.takeIf { it.isNotBlank() }?.let { country ->
                                                visitedCountries = visitedCountries + country
                                                passportPrefs.edit().putStringSet("visited", visitedCountries).apply()
                                            }
                                            player.play(station)
                                        }
                                        .padding(13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.size(42.dp).background(Midnight, RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) { Icon(Icons.Default.Radio, null, tint = Neon) }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(station.name, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        Text(
                                            listOf(station.country, station.tags.substringBefore(","))
                                                .filter { it.isNotBlank() }.joinToString(" • "),
                                            color = Color.LightGray, fontSize = 11.sp, maxLines = 1
                                        )
                                    }
                                    IconButton(onClick = {
                                        favourites = if (station.id in favourites) favourites - station.id
                                        else favourites + station.id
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

                current?.let { station ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp, max = 72.dp)
                            .background(CardBlue, RoundedCornerShape(13.dp))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = Neon, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text("NOW PLAYING", color = Neon, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(station.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                            val artistYear = listOf(currentArtist, currentYear).filter { it.isNotBlank() }.joinToString(" • ")
                            val statusLine = playbackError?.takeIf { it.isNotBlank() } ?: artistYear.ifBlank { "Artist/year not supplied by station" }
                            Text(
                                statusLine,
                                color = if (playbackError.isNullOrBlank()) Color.LightGray else Color(0xFFFF8A80),
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                        IconButton(onClick = { player.toggle() }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.PauseCircleFilled, "Pause", tint = Neon, modifier = Modifier.size(30.dp))
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                }
            }
        }
        }
    }
}


@Composable
private fun RadioGlobe(onCountrySelected: (String) -> Unit) {
    val destinations = listOf(
        Triple("Ireland", -8f, 53f),
        Triple("United Kingdom", -2f, 54f),
        Triple("France", 2f, 46f),
        Triple("United States", -98f, 39f),
        Triple("Brazil", -52f, -10f),
        Triple("India", 78f, 22f),
        Triple("Japan", 138f, 37f),
        Triple("Australia", 134f, -25f)
    )
    var rotation by remember { mutableFloatStateOf(0f) }
    var selected by remember { mutableStateOf("Ireland") }
    Canvas(
        Modifier.fillMaxWidth().height(238.dp)
            .pointerInput(rotation) {
                detectDragGestures { change, drag ->
                    change.consume()
                    rotation = (rotation + drag.x / size.width * 150f) % 360f
                }
            }
            .pointerInput(rotation) {
                detectTapGestures { tap ->
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radius = size.height * 0.43f
                    val hit = destinations.mapNotNull { item ->
                        val longitude = Math.toRadians((item.second + rotation).toDouble())
                        val latitude = Math.toRadians(item.third.toDouble())
                        val x = cx + (cos(latitude) * sin(longitude)).toFloat() * radius
                        val y = cy - sin(latitude).toFloat() * radius
                        val distance = (Offset(x, y) - tap).getDistance()
                        if (distance < 28f) item.first to distance else null
                    }.minByOrNull { it.second }
                    if (hit != null) {
                        selected = hit.first
                        onCountrySelected(hit.first)
                    }
                }
            }
    ) {
        val radius = size.height * 0.43f
        val center = Offset(size.width / 2f, size.height / 2f)
        val globe = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center.x-radius, center.y-radius, center.x+radius, center.y+radius)) }
        drawCircle(Color(0xFF0A3156), radius, center)
        drawCircle(Neon.copy(alpha = 0.65f), radius, center, style = Stroke(width = 2.dp.toPx()))
        clipPath(globe) {
            // Longitude and latitude lines create a recognisable spherical grid.
            for (i in -2..2) {
                val factor = i / 3f
                val width = radius * (1f - abs(factor) * 0.72f)
                drawOval(Color(0xFF35BFFF).copy(alpha = 0.28f), topLeft = Offset(center.x-width, center.y-radius), size = androidx.compose.ui.geometry.Size(width*2f, radius*2f), style = Stroke(width = 1.dp.toPx()))
                val y = center.y + factor * radius
                val half = radius * kotlin.math.sqrt(1f-factor*factor)
                drawLine(Color(0xFF35BFFF).copy(alpha = 0.24f), Offset(center.x-half,y), Offset(center.x+half,y), strokeWidth = 1.dp.toPx())
            }
            // Simplified illuminated continent silhouettes.
            val land = Color(0xFF25A879).copy(alpha = 0.82f)
            fun landmass(points: List<Pair<Float,Float>>) {
                val path = Path()
                points.forEachIndexed { index, p ->
                    val x = center.x + p.first * radius
                    val y = center.y + p.second * radius
                    if (index == 0) path.moveTo(x,y) else path.lineTo(x,y)
                }
                path.close()
                drawPath(path, land)
            }
            landmass(listOf(-0.82f to -0.55f, -0.50f to -0.78f, -0.20f to -0.55f, -0.28f to -0.18f, -0.50f to 0.02f, -0.60f to 0.42f, -0.78f to 0.18f))
            landmass(listOf(-0.42f to 0.18f, -0.18f to 0.22f, -0.10f to 0.58f, -0.28f to 0.92f, -0.42f to 0.55f))
            landmass(listOf(-0.04f to -0.60f, 0.22f to -0.78f, 0.55f to -0.62f, 0.82f to -0.35f, 0.60f to -0.08f, 0.35f to -0.20f, 0.18f to 0.02f, 0.02f to -0.18f))
            landmass(listOf(0.20f to 0.04f, 0.42f to 0.10f, 0.50f to 0.48f, 0.32f to 0.82f, 0.12f to 0.42f))
            landmass(listOf(0.62f to 0.48f, 0.90f to 0.42f, 0.94f to 0.68f, 0.72f to 0.78f))
            destinations.forEach { item ->
                val lon = Math.toRadians((item.second + rotation).toDouble())
                val lat = Math.toRadians(item.third.toDouble())
                val x = center.x + (cos(lat) * sin(lon)).toFloat() * radius
                val y = center.y - sin(lat).toFloat() * radius
                val depth = cos(lon).toFloat()
                if (depth > -0.12f) {
                    drawCircle(Color.White.copy(alpha = 0.9f), 5.dp.toPx(), Offset(x,y))
                    drawCircle(Neon, 2.7.dp.toPx(), Offset(x,y))
                }
            }
        }
        drawContext.canvas.nativeCanvas.apply {
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 11.sp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
            }
            drawText("DRAG TO ROTATE  •  TAP A DESTINATION", center.x, size.height - 5.dp.toPx(), paint)
        }
    }
}
