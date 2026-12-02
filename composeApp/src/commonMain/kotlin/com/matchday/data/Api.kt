package com.matchday.data
import com.matchday.domain.*
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

/** Set HOSTED_URL to your deployed backend (e.g. "https://matchday-api.azurewebsites.net") and flip USE_HOSTED to true. */
const val HOSTED_URL = "https://matchdayapp22970.azurewebsites.net"
const val USE_HOSTED = true
/** Platform default for local development (Android emulator -> 10.0.2.2, others -> localhost). */
expect fun localBaseUrl(): String
fun baseUrl(): String = if (USE_HOSTED) HOSTED_URL else localBaseUrl()

fun createClient(deviceId: String) = HttpClient {
    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    install(HttpTimeout) { requestTimeoutMillis = 25_000 }
    install(DefaultRequest) { header("X-Device-Id", deviceId) }
}

class ApiException(message: String) : Exception(message)

internal suspend inline fun <reified T> HttpResponse.ok(): T {
    if (!status.isSuccess()) throw ApiException(when (status.value) {
        429 -> "Rate limit reached, please try again later."
        404 -> "Not found."
        502 -> "The AI is unavailable right now. Please retry."
        else -> "Server error (${status.value})." })
    return body()
}

class MatchRepository(private val http: HttpClient, private val base: () -> String = ::baseUrl) {
    suspend fun matches(): List<Match> = http.get("${base()}/matches").ok()
}

/** Every AI call goes through here. Prompts live on the server. */
class AiRepository(private val http: HttpClient, private val base: () -> String = ::baseUrl) {
    suspend fun pundit(m: Match, kind: String, voice: Voice, lang: ContentLang): String =
        text("/ai/pundit", PunditRequest(m.id, kind, voice.name, lang.name))
    suspend fun explain(q: String, lang: ContentLang, simpler: Boolean): String =
        text("/ai/explain", ExplainRequest(q, lang.name, simpler))
    suspend fun recap(entries: List<JournalEntry>, lang: ContentLang): String =
        text("/ai/recap", RecapRequest(entries.map { RecapEntry(it.matchTitle, it.rating, it.note.take(300)) }, lang.name))
    suspend fun invite(matchTitle: String, party: String, tone: String, lang: ContentLang): String =
        text("/ai/invite", InviteRequest(matchTitle, party, tone, lang.name))
    suspend fun trivia(topic: String, lang: ContentLang): List<TriviaQuestion> =
        http.post("${base()}/ai/trivia") { contentType(ContentType.Application.Json); setBody(TriviaRequest(topic, lang.name)) }.ok()

    private suspend inline fun <reified T> text(path: String, body: T): String =
        http.post("${base()}$path") { contentType(ContentType.Application.Json); setBody(body) }.ok<AiText>().text
}

class PartyRepository(private val http: HttpClient, private val base: () -> String = ::baseUrl) {
    suspend fun create(matchId: String, name: String, creator: String, options: List<String>): Party =
        http.post("${base()}/parties") { contentType(ContentType.Application.Json); setBody(NewParty(matchId, name, creator, options)) }.ok()
    suspend fun get(code: String): Party = http.get("${base()}/parties/$code").ok()
    suspend fun join(code: String, name: String): Party =
        http.post("${base()}/parties/$code/join") { contentType(ContentType.Application.Json); setBody(JoinRequest(name)) }.ok()
    suspend fun vote(code: String, option: String): Party =
        http.post("${base()}/parties/$code/vote") { contentType(ContentType.Application.Json); setBody(VoteRequest(option)) }.ok()
}
