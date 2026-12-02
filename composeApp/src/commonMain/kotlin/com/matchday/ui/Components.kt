package com.matchday.ui
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matchday.domain.MatchStatus

private val crestColors = listOf(Color(0xFFC62828), Color(0xFF1565C0), Color(0xFF6A1B9A), Color(0xFFEF6C00),
    Color(0xFF00838F), Color(0xFF2E7D32), Color(0xFFAD1457), Color(0xFF37474F))

/** Placeholder club crest: initials on a colour derived from the team name. */
@Composable fun TeamBadge(name: String, size: Dp = 28.dp) {
    val words = name.split(' ').filter { it.isNotEmpty() }
    val initials = (if (words.size >= 2) "${words[0].first()}${words[1].first()}" else name.take(2)).uppercase()
    val color = crestColors[(name.hashCode().toLong() and 0x7fffffff).toInt() % crestColors.size]
    Box(Modifier.size(size).background(color, CircleShape), contentAlignment = Alignment.Center) {
        Text(initials, color = Color.White, fontSize = (size.value * 0.38f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable fun LiveDot() {
    val a by rememberInfiniteTransition().animateFloat(0.3f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse))
    Box(Modifier.size(7.dp).alpha(a).background(Color.White, CircleShape))
}

/** Status column of a fixture: pulsing red Live pill, "FT", or the local kickoff time. */
@Composable fun StatusBadge(status: MatchStatus, kickoff: String) {
    when (status) {
        MatchStatus.LIVE -> Row(Modifier.background(Pitch.Red, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LiveDot(); Text("Live", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
        MatchStatus.FINISHED -> Text("FT", fontWeight = FontWeight.Bold, color = Pitch.Muted)
        MatchStatus.SCHEDULED -> Text(kickoff, fontWeight = FontWeight.Black, color = Pitch.Deep, fontSize = 16.sp)
    }
}

/** Section label with a yellow touchline marker. */
@Composable fun SectionHeader(text: String) {
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(4.dp).height(16.dp).background(Pitch.Yellow, RoundedCornerShape(2.dp)))
        Text(text, style = MaterialTheme.typography.titleSmall, color = Pitch.Deep)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun <T> ChipChoice(items: List<T>, selected: T, name: (T) -> String, onPick: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items.forEach {
            FilterChip(selected == it, { onPick(it) }, { Text(name(it)) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Pitch.Turf, selectedLabelColor = Color.White))
        }
    }
}
