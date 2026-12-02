package com.matchday
import com.matchday.data.*
import com.matchday.domain.*
import io.ktor.client.*
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ApiTest {
    private fun client(status: HttpStatusCode, body: String) = HttpClient(MockEngine {
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
    }) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }

    private val match = Match("1", "L", Team("A"), Team("B"), "2026-12-01T20:00:00Z", MatchStatus.SCHEDULED)

    @Test fun punditReturnsText() = runTest {
        val repo = AiRepository(client(HttpStatusCode.OK, """{"text":"Big game!"}"""), { "http://x" })
        assertEquals("Big game!", repo.pundit(match, "preview", Voice.HYPE, ContentLang.EN))
    }
    @Test fun rateLimitGivesFriendlyError() = runTest {
        val repo = AiRepository(client(HttpStatusCode.TooManyRequests, """{"error":"rate_limited"}"""), { "http://x" })
        assertFailsWith<ApiException> { repo.explain("offside", ContentLang.EN, false) }
    }
    @Test fun triviaParses() = runTest {
        val q = """[{"text":"Q","options":["a","b","c","d"],"correctIndex":1,"explanation":"e"}]"""
        val repo = AiRepository(client(HttpStatusCode.OK, q), { "http://x" })
        assertEquals(1, repo.trivia("t", ContentLang.DE).size)
    }
}
