package com.matchday
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.matchday.data.*
import com.matchday.domain.Match
import com.matchday.feature.*
import com.matchday.ui.*
import com.russhwolf.settings.Settings
import org.koin.compose.KoinApplication
import org.koin.dsl.module

private val appModule = module {
    single<Settings> { Settings() }
    single { createClient(deviceId(get())) }
    single { MatchRepository(get()) }
    single { AiRepository(get()) }
    single { PartyRepository(get()) }
    single { JournalStore(get()) }
}

@Composable private fun AppHeader() {
    Row(Modifier.fillMaxWidth().background(Pitch.Deep).statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Filled.SportsSoccer, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
        Column {
            Text("Matchday", color = Color.White, style = MaterialTheme.typography.titleLarge)
            Text("Before, during and after the match", color = Color(0xB3FFFFFF), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable fun App() {
    KoinApplication(application = { modules(appModule) }) {
        MatchdayTheme {
            var tab by remember { mutableStateOf(0) }
            var open by remember { mutableStateOf<Match?>(null) }
            var journalPrefill by remember { mutableStateOf<String?>(null) }
            val tabs = listOf("Matches" to Icons.Filled.SportsSoccer, "Play" to Icons.Filled.EmojiEvents,
                "Journal" to Icons.Filled.Book, "Parties" to Icons.Filled.Groups)
            Scaffold(
                topBar = { AppHeader() },
                bottomBar = {
                    NavigationBar(containerColor = Pitch.Deep) {
                        tabs.forEachIndexed { i, (label, icon) ->
                            NavigationBarItem(
                                selected = tab == i, onClick = { tab = i; open = null },
                                icon = { Icon(icon, contentDescription = label) }, label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Pitch.Deep, selectedTextColor = Color.White, indicatorColor = Pitch.Yellow,
                                    unselectedIconColor = Color(0xB3FFFFFF), unselectedTextColor = Color(0xB3FFFFFF)))
                        }
                    }
                },
            ) { pad ->
                Surface(Modifier.padding(pad).fillMaxSize()) {
                    val m = open
                    when {
                        m != null -> MatchScreen(m, onBack = { open = null },
                            onAddJournal = { journalPrefill = it.title; open = null; tab = 2 },
                            onPlay = { open = null; tab = 1 }, onParty = { open = null; tab = 3 })
                        tab == 0 -> MatchesScreen { open = it }
                        tab == 1 -> PlayTab()
                        tab == 2 -> JournalScreen(journalPrefill) { journalPrefill = null }
                        else -> PartiesScreen()
                    }
                }
            }
        }
    }
}

@Composable private fun PlayTab() {
    var sub by remember { mutableStateOf(0) }
    Screen("Play") {
        TabRow(sub, containerColor = Color.Transparent, contentColor = Pitch.Deep) {
            Tab(sub == 0, { sub = 0 }, text = { Text("Explainer") })
            Tab(sub == 1, { sub = 1 }, text = { Text("Trivia Duel") })
        }
        if (sub == 0) ExplainerContent() else TriviaContent()
    }
}
