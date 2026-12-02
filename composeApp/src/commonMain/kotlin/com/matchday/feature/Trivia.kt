package com.matchday.feature
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.matchday.data.AiRepository
import com.matchday.domain.*
import com.matchday.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

sealed interface TriviaState {
    data object Setup : TriviaState
    data object Loading : TriviaState
    data class Failed(val msg: String) : TriviaState
    data class Playing(val qs: List<TriviaQuestion>, val idx: Int = 0, val scores: List<Int> = listOf(0, 0), val picked: Int? = null) : TriviaState
    data class Done(val scores: List<Int>) : TriviaState
}

class TriviaVM(private val ai: AiRepository) : ViewModel() {
    val state = MutableStateFlow<TriviaState>(TriviaState.Setup)
    var topic = ""; var lang = ContentLang.EN
    fun start(t: String, l: ContentLang) {
        topic = t; lang = l
        viewModelScope.launch {
            state.value = TriviaState.Loading
            state.value = runCatching { ai.trivia(t, l) }.fold({ TriviaState.Playing(it) }, { TriviaState.Failed(it.message ?: "Error") })
        }
    }
    /** Players alternate: P1 takes odd questions, P2 even ones. picked = -1 means time ran out. */
    fun answer(i: Int) {
        val s = state.value as? TriviaState.Playing ?: return
        if (s.picked != null) return
        val player = s.idx % 2
        val scores = s.scores.toMutableList()
        if (i == s.qs[s.idx].correctIndex) scores[player] += 1
        state.value = s.copy(picked = i, scores = scores)
    }
    fun next() {
        val s = state.value as? TriviaState.Playing ?: return
        state.value = if (s.idx + 1 >= s.qs.size) TriviaState.Done(s.scores) else s.copy(idx = s.idx + 1, picked = null)
    }
    fun reset() { state.value = TriviaState.Setup }
}

/** Two player tiles; the player whose turn it is lights up yellow. */
@Composable private fun Scoreboard(scores: List<Int>, active: Int?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        scores.forEachIndexed { i, sc ->
            val on = active == i
            Row(Modifier.weight(1f).background(if (on) Pitch.Yellow else Pitch.Deep, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("Player ${i + 1}", color = if (on) Pitch.Ink else Color.White, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("$sc", color = if (on) Pitch.Ink else Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable fun TriviaContent() {
    val ai = koinInject<AiRepository>()
    val vm = viewModel { TriviaVM(ai) }
    val s by vm.state.collectAsState()
    var topic by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf(ContentLang.EN) }
    var reported by remember { mutableStateOf(setOf<String>()) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (val st = s) {
            TriviaState.Setup -> {
                Text("Two players, one device. You take turns answering 10 questions.", color = Pitch.Muted)
                OutlinedTextField(topic, { topic = it.take(100) }, label = { Text("Team, era or tournament") }, modifier = Modifier.fillMaxWidth())
                ChipChoice(listOf("World Cup 1998", "Premier League", "Bundesliga", "La Liga"), "", { it }) { topic = it }
                ChipChoice(ContentLang.entries, lang, { it.label }) { lang = it }
                Button({ vm.start(topic, lang) }, Modifier.fillMaxWidth(), enabled = topic.isNotBlank()) { Text("Kick off") }
            }
            TriviaState.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp), color = Pitch.Turf, strokeWidth = 3.dp); Text("Writing the questions…") }
            is TriviaState.Failed -> {
                Text(st.msg, color = Pitch.Red)
                Button({ vm.start(topic, lang) }) { Text("Retry") }; TextButton({ vm.reset() }) { Text("Back") } }
            is TriviaState.Playing -> {
                val q = st.qs[st.idx]
                var secs by remember(st.idx) { mutableStateOf(15) }
                LaunchedEffect(st.idx, st.picked) {
                    if (st.picked == null) { while (secs > 0) { delay(1000); secs-- }; vm.answer(-1) }
                }
                Scoreboard(st.scores, st.idx % 2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Question ${st.idx + 1} of ${st.qs.size}", color = Pitch.Muted)
                    Spacer(Modifier.weight(1f))
                    Text("${secs}s", fontWeight = FontWeight.Black, color = if (secs <= 5) Pitch.Red else Pitch.Deep)
                }
                LinearProgressIndicator(progress = { secs / 15f }, modifier = Modifier.fillMaxWidth(),
                    color = if (secs <= 5) Pitch.Red else Pitch.Turf, trackColor = Pitch.Mint)
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Pitch.Deep)) {
                    Text(q.text, Modifier.padding(18.dp), color = Color.White, style = MaterialTheme.typography.titleMedium)
                }
                q.options.forEachIndexed { i, o ->
                    val color = when {
                        st.picked == null -> Color.White
                        i == q.correctIndex -> Color(0xFFCDEBD7)
                        i == st.picked -> Color(0xFFF7C9C6)
                        else -> Color.White
                    }
                    OutlinedButton({ vm.answer(i) }, Modifier.fillMaxWidth(), enabled = st.picked == null, shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = color, contentColor = Pitch.Ink,
                            disabledContainerColor = color, disabledContentColor = Pitch.Ink)) {
                        Text("${'A' + i}   $o", Modifier.fillMaxWidth())
                    }
                }
                if (st.picked != null) {
                    Text(if (st.picked == -1) "Time's up! ${q.explanation}" else q.explanation)
                    AiBadge()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ vm.next() }) { Text(if (st.idx + 1 >= st.qs.size) "Final whistle" else "Next question") }
                        TextButton({ reported = reported + q.text }, enabled = q.text !in reported) {
                            Text(if (q.text in reported) "Reported" else "Report wrong question") }
                    }
                }
            }
            is TriviaState.Done -> {
                val (a, b) = st.scores
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.EmojiEvents, null, tint = Pitch.Gold, modifier = Modifier.size(72.dp))
                    Text(if (a == b) "It's a draw!" else "Player ${if (a > b) 1 else 2} wins!", style = MaterialTheme.typography.headlineSmall, color = Pitch.Deep)
                }
                Scoreboard(st.scores, if (a == b) null else if (a > b) 0 else 1)
                Button({ vm.start(vm.topic, vm.lang) }, Modifier.fillMaxWidth()) { Text("Rematch") }
                TextButton({ vm.reset() }) { Text("New topic") }
            }
        }
    }
}
