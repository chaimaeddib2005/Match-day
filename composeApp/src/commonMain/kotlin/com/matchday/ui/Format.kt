package com.matchday.ui
import kotlinx.datetime.*

private fun two(n: Int) = n.toString().padStart(2, '0')

/** Kickoff in the viewer's own time zone, e.g. "20:45". */
fun localTime(iso: String): String = runCatching {
    val dt = Instant.parse(iso).toLocalDateTime(TimeZone.currentSystemDefault()); "${two(dt.hour)}:${two(dt.minute)}"
}.getOrDefault(iso.take(16))

/** "Today", "Tomorrow", "Yesterday" or "Sat, 5 Dec". */
fun dayLabel(iso: String): String = runCatching {
    val tz = TimeZone.currentSystemDefault()
    val d = Instant.parse(iso).toLocalDateTime(tz).date
    val today = Clock.System.now().toLocalDateTime(tz).date
    when (d) {
        today -> "Today"
        today.plus(1, DateTimeUnit.DAY) -> "Tomorrow"
        today.minus(1, DateTimeUnit.DAY) -> "Yesterday"
        else -> "${d.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)}, ${d.dayOfMonth} ${d.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)}"
    }
}.getOrDefault(iso.take(10))
