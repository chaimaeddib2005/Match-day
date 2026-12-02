package com.matchday.feature
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.matchday.data.AiRepository
import com.matchday.domain.ContentLang
import com.matchday.ui.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

class ExplainVM(private val ai: AiRepository) : ViewModel() {
    val state = MutableStateFlow<UiState<String>>(UiState.Idle)
    fun ask(q: String, l: ContentLang, simpler: Boolean) {
        viewModelScope.launch { state.value = UiState.Loading; state.value = load { ai.explain(q, l, simpler) } } }
}

@Composable fun ExplainerContent() {
    val ai = koinInject<AiRepository>()
    val vm = viewModel { ExplainVM(ai) }
    val s by vm.state.collectAsState()
    var q by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf(ContentLang.EN) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(q, { q = it.take(200) }, label = { Text("Ask about a rule or term") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("offside", "xG", "VAR").forEach { c -> AssistChip({ q = c; vm.ask(c, lang, false) }, { Text(c) }) } }
        ChipChoice(ContentLang.entries, lang, { it.label }) { lang = it }
        Button({ vm.ask(q, lang, false) }, Modifier.fillMaxWidth(), enabled = q.isNotBlank()) { Text("Explain") }
        ResultCard(s) { vm.ask(q, lang, false) }
        if (s is UiState.Ok) OutlinedButton({ vm.ask(q, lang, true) }) { Text("Simpler") }
    }
}
