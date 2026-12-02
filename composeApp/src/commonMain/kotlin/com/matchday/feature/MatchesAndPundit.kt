package com.matchday.feature
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.matchday.data.*
import com.matchday.domain.*
import com.matchday.ui.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

class MatchesVM(private val repo: MatchRepository) : ViewModel() {
    val state = MutableStateFlow<UiState<List<Match>>>(UiState.Loading)
    init { reload() }
    fun reload() { viewModelScope.launch { state.value = UiState.Loading; state.value = load { repo.matches() } } }
}

@Composable private fun TeamRow(name: String) {
    Row(Modifier.height(28.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TeamBadge(name, 28.dp)
        Text(name, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable private fun ScoreDigit(v: Int?) {
    Box(Modifier.height(28.dp).widthIn(min = 20.dp), contentAlignment = Alignment.Center) {
        Text(v?.toString() ?: "–", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Pitch.Deep)
    }
}

/** Fixture card in live-score style: status on the left, stacked teams, score column on the right. */
@Composable private fun MatchCard(m: Match, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(m.competition, style = MaterialTheme.typography.labelMedium, color = Pitch.Muted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(72.dp), contentAlignment = Alignment.CenterStart) { StatusBadge(m.status, localTime(m.kickoff)) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { TeamRow(m.home.name); TeamRow(m.away.name) }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScoreDigit(m.score?.home); ScoreDigit(m.score?.away) }
            }
        }
    }
}

@Composable fun MatchesScreen(onOpen: (Match) -> Unit) {
    val repo = koinInject<MatchRepository>()
    val vm = viewModel { MatchesVM(repo) }
    val s by vm.state.collectAsState()
    when (val st = s) {
        UiState.Loading, UiState.Idle -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Pitch.Turf) }
        is UiState.Err -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(st.msg, color = Pitch.Red); Button({ vm.reload() }) { Text("Retry") } }
        is UiState.Ok -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Fixtures", style = MaterialTheme.typography.headlineSmall, color = Pitch.Deep)
                    Spacer(Modifier.weight(1f))
                    TextButton({ vm.reload() }) { Text("Refresh") }
                }
                if (st.v.isEmpty()) Text("No matches in the next few days for the followed competitions. Check back on matchday.", color = Pitch.Muted)
            }
            st.v.sortedBy { it.kickoff }.groupBy { dayLabel(it.kickoff) }.forEach { (label, ms) ->
                item { SectionHeader(label) }
                items(ms) { m -> MatchCard(m) { onOpen(m) } }
            }
        }
    }
}

class PunditVM(private val ai: AiRepository) : ViewModel() {
    val state = MutableStateFlow<UiState<String>>(UiState.Idle)
    fun generate(m: Match, kind: String, v: Voice, l: ContentLang) {
        viewModelScope.launch { state.value = UiState.Loading; state.value = load { ai.pundit(m, kind, v, l) } } }
}

@Composable private fun HeroTeam(name: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TeamBadge(name, 56.dp)
        Text(name, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** Match screen: pitch hero with the score, a context action by match state, and Pocket Pundit. */
@Composable fun MatchScreen(m: Match, onBack: () -> Unit, onAddJournal: (Match) -> Unit, onPlay: () -> Unit, onParty: () -> Unit) {
    val ai = koinInject<AiRepository>()
    val vm = viewModel(key = m.id) { PunditVM(ai) }
    val s by vm.state.collectAsState()
    var voice by remember { mutableStateOf(Voice.HYPE) }
    var lang by remember { mutableStateOf(ContentLang.EN) }
    val kind = if (m.status == MatchStatus.FINISHED) "recap" else "preview"
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        PitchBackdrop(Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(24.dp))) {
            Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween) {
                Text(m.competition, color = Color(0xCCFFFFFF), style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    HeroTeam(m.home.name, Modifier.weight(1f))
                    Text(m.score?.let { "${it.home} – ${it.away}" } ?: localTime(m.kickoff), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Black)
                    HeroTeam(m.away.name, Modifier.weight(1f))
                }
                when (m.status) {
                    MatchStatus.LIVE -> StatusBadge(m.status, "")
                    MatchStatus.FINISHED -> Text("Full time", color = Pitch.Yellow, fontWeight = FontWeight.Bold)
                    MatchStatus.SCHEDULED -> Text(dayLabel(m.kickoff), color = Pitch.Yellow, fontWeight = FontWeight.Bold)
                }
            }
        }
        when (m.status) {
            MatchStatus.SCHEDULED -> Button(onParty, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Pitch.Yellow, contentColor = Pitch.Ink)) { Text("Create watch party") }
            MatchStatus.LIVE -> Button(onPlay, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Pitch.Yellow, contentColor = Pitch.Ink)) { Text("Explain a rule or play trivia") }
            MatchStatus.FINISHED -> Button({ onAddJournal(m) }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Pitch.Yellow, contentColor = Pitch.Ink)) { Text("Add to journal") }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pocket Pundit", style = MaterialTheme.typography.titleLarge, color = Pitch.Deep)
                Text(if (kind == "recap") "Get the recap in the voice you like." else "Get a preview in the voice you like.", color = Pitch.Muted)
                Text("Voice", style = MaterialTheme.typography.labelLarge)
                ChipChoice(Voice.entries, voice, { it.label }) { voice = it }
                Text("Language", style = MaterialTheme.typography.labelLarge)
                ChipChoice(ContentLang.entries, lang, { it.label }) { lang = it }
                Button({ vm.generate(m, kind, voice, lang) }, Modifier.fillMaxWidth()) { Text(if (kind == "recap") "Generate recap" else "Generate preview") }
            }
        }
        ResultCard(s) { vm.generate(m, kind, voice, lang) }
    }
}
