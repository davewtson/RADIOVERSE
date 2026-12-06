package com.radioverse.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import kotlinx.coroutines.launch

private val Midnight = Color(0xFF071426)
private val CardBlue = Color(0xFF10243D)
private val Neon = Color(0xFF24B8FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val player = RadioPlayer(this)
        setContent {
            RadioverseScreen(RadioBrowserApi(), player)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioverseScreen(api: RadioBrowserApi, player: RadioPlayer) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var stations by remember { mutableStateOf<List<RadioStation>>(emptyList()) }
    var current by remember { mutableStateOf<RadioStation?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var favourites by remember { mutableStateOf(setOf<String>()) }
    var favouriteTab by remember { mutableStateOf(false) }

    fun refresh(term: String = query) {
        scope.launch {
            loading = true
            error = null
            try {
                stations = api.load(term)
            } catch (e: Exception) {
                error = e.message ?: "Unable to load stations"
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh("") }

    MaterialTheme(colorScheme = darkColorScheme(primary = Neon, background = Midnight, surface = CardBlue)) {
        Scaffold(
            containerColor = Midnight,
            bottomBar = {
                NavigationBar(containerColor = CardBlue) {
                    NavigationBarItem(
                        selected = !favouriteTab,
                        onClick = { favouriteTab = false },
                        icon = { Icon(Icons.Default.Public, null) },
                        label = { Text("Explore") }
                    )
                    NavigationBarItem(
                        selected = favouriteTab,
                        onClick = { favouriteTab = true },
                        icon = { Icon(Icons.Default.Favorite, null) },
                        label = { Text("Favourites") }
                    )
                }
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)
            ) {
                Spacer(Modifier.height(20.dp))
                Text("RADIOVERSE", color = Neon, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("THE WORLD IS ON AIR", color = Color.LightGray, fontSize = 11.sp, letterSpacing = 3.sp)
                Spacer(Modifier.height(18.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search stations or countries") },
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
                Spacer(Modifier.height(16.dp))
                Text(
                    if (favouriteTab) "YOUR FAVOURITES"
                    else if (query.isBlank()) "POPULAR AROUND THE WORLD" else "SEARCH RESULTS",
                    color = Neon, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp
                )

                when {
                    loading -> Box(
                        Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator(color = Neon) }

                    error != null -> Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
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
                                            player.play(station)
                                        }
                                        .padding(13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.size(42.dp).background(Midnight, RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Radio, null, tint = Neon)
                                    }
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
                                            if (station.id in favourites) Icons.Default.Favorite
                                            else Icons.Default.FavoriteBorder,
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
                        Modifier.fillMaxWidth().background(CardBlue, RoundedCornerShape(15.dp)).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("NOW PLAYING", color = Neon, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(station.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(station.country, color = Color.LightGray, fontSize = 11.sp)
                        }
                        IconButton(onClick = { player.toggle() }) {
                            Icon(Icons.Default.PauseCircleFilled, "Pause", tint = Neon, modifier = Modifier.size(36.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}
