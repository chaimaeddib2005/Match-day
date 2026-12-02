package com.matchday.feature
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matchday.data.*
import com.matchday.domain.*
import com.matchday.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import org.koin.compose.koinInject

@Composable fun PartiesScreen() {
    val parties = koinInject<PartyRepository>()
    val matchesRepo = koinInject<MatchRepository>()
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf<Party?>(null) }
    var me by remember { mutableStateOf("") }
    var matches by remember { mutableStateOf<List<Match>>(emptyList()) }
    var chosen by remember { mutableStateOf<Match?>(null) }
    var name by remember { mutableStateOf("") }
    var options by remember { mutableStateOf("Bar Central, My place, 20:00, 21:00") }
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { runCatching { matchesRepo.matches() }.onSuccess { matches = it.filter { m -> m.status != MatchStatus.FINISHED }; chosen = matches.firstOrNull() } }

    val p = current
    if (p != null) { PartyView(p, parties, { current = it }) { current = null }; return }

    Screen("Watch Parties") {
        error?.let { Text(it, color = Pitch.Red) }
        OutlinedTextField(me, { me = it.take(30) }, label = { Text("Your display name") }, modifier = Modifier.fillMaxWidth())
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Create a party", style = MaterialTheme.typography.titleLarge, color = Pitch.Deep)
                if (matches.isNotEmpty() && chosen != null) Picker("Match", matches, chosen!!, { it.title }) { chosen = it }
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Party name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(options, { options = it }, label = { Text("Vote options (comma-separated places or times)") }, modifier = Modifier.fillMaxWidth())
                Button({ scope.launch { error = null
                    runCatching { parties.create(chosen!!.id, name, me, options.split(",")) }.onSuccess { current = it }.onFailure { error = it.message } } },
                    Modifier.fillMaxWidth(), enabled = chosen != null && name.isNotBlank() && me.isNotBlank()) { Text("Create party") }
            }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Join with a code", style = MaterialTheme.typography.titleLarge, color = Pitch.Deep)
                OutlinedTextField(code, { code = it.uppercase().take(5) }, label = { Text("Party code") }, modifier = Modifier.fillMaxWidth())
                Button({ scope.launch { error = null
                    runCatching { parties.join(code, me) }.onSuccess { current = it }.onFailure { error = it.message } } },
                    Modifier.fillMaxWidth(), enabled = code.length == 5 && me.isNotBlank()) { Text("Join party") }
            }
        }
    }
}

@Composable private fun CountdownTile(value: Long, label: String) {
    Column(Modifier.background(Pitch.Deep, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString().padStart(2, '0'), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
        Text(label, color = Color(0xB3FFFFFF), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable private fun PartyView(initial: Party, repo: PartyRepository, onUpdate: (Party) -> Unit, onLeave: () -> Unit) {
    val ai = koinInject<AiRepository>()
    val scope = rememberCoroutineScope()
    var party by remember { mutableStateOf(initial) }
    var now by remember { mutableStateOf(Clock.System.now()) }
    var invite by remember { mutableStateOf<UiState<String>>(UiState.Idle) }
    var tone by remember { mutableStateOf("fun") }
    var lang by remember { mutableStateOf(ContentLang.EN) }
    // Poll every 3 s so every device sees the same members and votes.
    LaunchedEffect(initial.code) { while (true) { runCatching { repo.get(initial.code) }.onSuccess { party = it }; delay(3000) } }
    LaunchedEffect(Unit) { while (true) { now = Clock.System.now(); delay(1000) } }
    val left = runCatching { Instant.parse(party.kickoff) - now }.getOrNull()
    fun doInvite() { scope.launch { invite = UiState.Loading; invite = load { ai.invite(party.matchTitle, party.name, tone, lang) } } }
    val total = party.votes.values.sum().coerceAtLeast(1)

    Screen(party.name) {
        TextButton(onLeave) { Text("Leave party") }
        Text(party.matchTitle, style = MaterialTheme.typography.titleMedium)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Pitch.Deep)) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Share this code with friends", color = Color(0xB3FFFFFF), style = MaterialTheme.typography.labelMedium)
                Text(party.code, color = Pitch.Yellow, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = 8.sp)
            }
        }
        left?.let { d ->
            val s = d.inWholeSeconds
            if (s <= 0) Text("Kickoff!", style = MaterialTheme.typography.headlineSmall, color = Pitch.Red)
            else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Kickoff in", color = Pitch.Muted)
                CountdownTile(s / 86400, "days"); CountdownTile(s % 86400 / 3600, "hours"); CountdownTile(s % 3600 / 60, "min"); CountdownTile(s % 60, "sec")
            }
        }
        SectionHeader("Who's in (${party.members.size})")
        Text(party.members.joinToString(", "))
        SectionHeader("Vote")
        party.votes.entries.forEach { (opt, n) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(opt, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("$n", fontWeight = FontWeight.Black, color = Pitch.Deep)
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton({ scope.launch { runCatching { repo.vote(party.code, opt) }.onSuccess { party = it; onUpdate(it) } } }) { Text("Vote") }
                }
                LinearProgressIndicator(progress = { n / total.toFloat() }, modifier = Modifier.fillMaxWidth(), color = Pitch.Turf, trackColor = Pitch.Mint)
            }
        }
        HorizontalDivider()
        Text("Invite text", style = MaterialTheme.typography.titleLarge, color = Pitch.Deep)
        ChipChoice(listOf("fun", "chill", "serious"), tone, { it }) { tone = it }
        ChipChoice(ContentLang.entries, lang, { it.label }) { lang = it }
        Button(::doInvite, Modifier.fillMaxWidth()) { Text("Write invite") }
        ResultCard(invite, ::doInvite)
    }
}
