package com.matchday.feature
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.matchday.data.*
import com.matchday.domain.*
import com.matchday.ui.*
import kotlinx.coroutines.launch
import kotlinx.datetime.*
import org.koin.compose.koinInject

@Composable fun JournalScreen(prefillTitle: String?, onPrefillUsed: () -> Unit) {
    val store = koinInject<JournalStore>()
    val ai = koinInject<AiRepository>()
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf(store.all()) }
    var adding by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var rating by remember { mutableStateOf(3) }
    var note by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf(ContentLang.EN) }
    var recap by remember { mutableStateOf<UiState<String>>(UiState.Idle) }
    LaunchedEffect(prefillTitle) { if (prefillTitle != null) { title = prefillTitle; adding = true; onPrefillUsed() } }
    fun doRecap() { scope.launch { recap = UiState.Loading; recap = load { ai.recap(entries, lang) } } }

    Screen("Fan Journal") {
        if (adding) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(title, { title = it.take(80) }, label = { Text("Match") }, modifier = Modifier.fillMaxWidth())
                    Text("Rating", style = MaterialTheme.typography.labelLarge)
                    ChipChoice((1..5).toList(), rating, { "★".repeat(it) }) { rating = it }
                    OutlinedTextField(note, { note = it.take(500) }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({
                            store.add(JournalEntry(Clock.System.now().toEpochMilliseconds(), title.trim(), rating, note.trim(), Clock.System.now().toEpochMilliseconds()))
                            entries = store.all(); adding = false; title = ""; note = ""; rating = 3
                        }, enabled = title.isNotBlank()) { Text("Save entry") }
                        TextButton({ adding = false }) { Text("Cancel") }
                    }
                }
            }
        } else {
            Button({ adding = true }) { Text("New entry") }
        }
        if (entries.isEmpty()) Text("No entries yet. After a match, tap \"Add to journal\" or start one here.", color = Pitch.Muted)
        entries.forEach { e ->
            val strip = when { e.rating >= 4 -> Pitch.Turf; e.rating == 3 -> Pitch.Yellow; else -> Pitch.Red }
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(2.dp)) {
                Row(Modifier.height(IntrinsicSize.Min)) {
                    Box(Modifier.width(6.dp).fillMaxHeight().background(strip))
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(e.matchTitle, style = MaterialTheme.typography.titleMedium)
                        Text("${"★".repeat(e.rating)}${"☆".repeat(5 - e.rating)}", color = Pitch.Gold)
                        Text(Instant.fromEpochMilliseconds(e.createdAt).toLocalDateTime(TimeZone.currentSystemDefault()).date.toString(),
                            style = MaterialTheme.typography.labelMedium, color = Pitch.Muted)
                        if (e.note.isNotBlank()) Text(e.note)
                        TextButton({ store.delete(e.id); entries = store.all() }) { Text("Delete") }
                    }
                }
            }
        }
        HorizontalDivider()
        Text("Season recap", style = MaterialTheme.typography.titleLarge, color = Pitch.Deep)
        ChipChoice(ContentLang.entries, lang, { it.label }) { lang = it }
        Button(::doRecap, Modifier.fillMaxWidth(), enabled = entries.size >= 3) { Text("Write my season recap") }
        if (entries.size < 3) Text("Add at least 3 entries (you have ${entries.size}).", style = MaterialTheme.typography.bodySmall, color = Pitch.Muted)
        ResultCard(recap, ::doRecap)
    }
}
