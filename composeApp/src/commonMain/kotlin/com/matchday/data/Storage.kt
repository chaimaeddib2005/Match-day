package com.matchday.data
import com.matchday.domain.JournalEntry
import com.russhwolf.settings.Settings
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Offline journal, persisted on-device as JSON via Multiplatform Settings. */
class JournalStore(private val settings: Settings) {
    private val json = Json { ignoreUnknownKeys = true }
    fun all(): List<JournalEntry> = runCatching {
        json.decodeFromString<List<JournalEntry>>(settings.getString(KEY, "[]")) }.getOrDefault(emptyList()).sortedByDescending { it.createdAt }
    fun add(e: JournalEntry) = save(all() + e)
    fun delete(id: Long) = save(all().filterNot { it.id == id })
    private fun save(l: List<JournalEntry>) = settings.putString(KEY, json.encodeToString(l))
    private companion object { const val KEY = "journal" }
}

fun deviceId(settings: Settings): String =
    settings.getString("device_id", "").ifEmpty {
        List(24) { "abcdefghijklmnopqrstuvwxyz0123456789".random() }.joinToString("").also { settings.putString("device_id", it) } }
