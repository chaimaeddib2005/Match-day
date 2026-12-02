package com.matchday.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Ok<T>(val v: T) : UiState<T>
    data class Err(val msg: String) : UiState<Nothing>
}

suspend fun <T> load(block: suspend () -> T): UiState<T> =
    runCatching { block() }.fold({ UiState.Ok(it) }, { UiState.Err(it.message ?: "Something went wrong.") })

@Composable fun AiBadge() {
    Box(Modifier.background(Color(0xFFE4EADF), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Text("AI-generated", style = MaterialTheme.typography.labelSmall, color = Pitch.Muted)
    }
}

/** AI output shown as a commentary box: yellow touchline on the left, Copy button, AI label. */
@Composable fun ResultCard(state: UiState<String>, onRetry: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    when (state) {
        UiState.Idle -> {}
        UiState.Loading -> Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(24.dp), color = Pitch.Turf, strokeWidth = 3.dp); Text("Generating…") }
        is UiState.Err -> Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFBE4E2))) {
            Column(Modifier.padding(16.dp)) {
                Text(state.msg, color = Pitch.Red)
                TextButton(onRetry) { Text("Retry") }
            } }
        is UiState.Ok -> Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp)) {
            Row(Modifier.height(IntrinsicSize.Min)) {
                Box(Modifier.width(6.dp).fillMaxHeight().background(Pitch.Yellow))
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(state.v, lineHeight = MaterialTheme.typography.bodyLarge.lineHeight)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        AiBadge(); Spacer(Modifier.weight(1f))
                        TextButton({ clipboard.setText(AnnotatedString(state.v)) }) { Text("Copy") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun <T> Picker(label: String, items: List<T>, selected: T, name: (T) -> String, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(open, { open = it }) {
        OutlinedTextField(name(selected), {}, readOnly = true, label = { Text(label) },
            modifier = Modifier.menuAnchor().fillMaxWidth())
        ExposedDropdownMenu(open, { open = false }) {
            items.forEach { DropdownMenuItem({ Text(name(it)) }, { onPick(it); open = false }) } }
    }
}

@Composable fun Screen(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Pitch.Deep)
        content()
    }
}
