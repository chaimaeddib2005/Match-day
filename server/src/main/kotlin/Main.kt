import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation as ClientContentNegotiation
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation as ServerContentNegotiation
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.*
import kotlinx.serialization.*
import kotlinx.serialization.json.*
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

// ---------- DTOs ----------
@Serializable data class Team(val name: String)
@Serializable data class Score(val home: Int, val away: Int)
@Serializable data class Match(val id: String, val competition: String, val home: Team, val away: Team,
                               val kickoff: String, val status: String, val score: Score? = null)
@Serializable data class PunditReq(val matchId: String, val kind: String, val voice: String, val language: String)
@Serializable data class ExplainReq(val question: String, val language: String, val simpler: Boolean)
@Serializable data class TriviaReq(val topic: String, val language: String)
@Serializable data class RecapEntry(val matchTitle: String, val rating: Int, val note: String)
@Serializable data class RecapReq(val entries: List<RecapEntry>, val language: String)
@Serializable data class InviteReq(val matchTitle: String, val partyName: String, val tone: String, val language: String)
@Serializable data class AiText(val text: String)
@Serializable data class TriviaQuestion(val text: String, val options: List<String>, val correctIndex: Int, val explanation: String)
@Serializable data class Party(val code: String, val matchId: String, val matchTitle: String, val name: String,
                               val kickoff: String, val members: List<String>, val votes: Map<String, Int>)
@Serializable data class NewParty(val matchId: String, val name: String, val creator: String, val options: List<String>)
@Serializable data class JoinReq(val name: String)
@Serializable data class VoteReq(val option: String)
@Serializable data class ErrorBody(val error: String)

val json = Json { ignoreUnknownKeys = true }
val http = HttpClient(CIO) { install(ClientContentNegotiation) { json(json) } }
val FOOTBALL_KEY: String? = System.getenv("FOOTBALL_DATA_KEY")
val GEMINI_KEY: String? = System.getenv("GEMINI_API_KEY")
val GEMINI_MODEL = System.getenv("GEMINI_MODEL") ?: "gemini-3.5-flash-lite"
val langName = mapOf("EN" to "English", "FR" to "French", "DE" to "German", "ES" to "Spanish")

// ---------- Fixtures (football-data.org, 60 s cache, bundled sample fallback) ----------
val sample = listOf(
    Match("1", "Sample League", Team("FC Barcelona"), Team("Real Madrid"), "2026-12-05T20:00:00Z", "SCHEDULED"),
    Match("2", "Sample League", Team("Bayern München"), Team("Borussia Dortmund"), "2026-11-21T17:30:00Z", "FINISHED", Score(3, 2)),
    Match("3", "Sample League", Team("Paris Saint-Germain"), Team("Olympique Marseille"), "2026-11-22T20:45:00Z", "LIVE", Score(1, 1)),
)
var cache: Pair<Long, List<Match>>? = null

suspend fun fixtures(): List<Match> {
    cache?.takeIf { System.currentTimeMillis() - it.first < 60_000 }?.let { return it.second }
    val key = FOOTBALL_KEY ?: return sample
    return try {
        val today = java.time.LocalDate.now(java.time.ZoneOffset.UTC)
        val response = http.get("https://api.football-data.org/v4/matches") {
            header("X-Auth-Token", key)
            parameter("dateFrom", today.minusDays(1).toString())
            parameter("dateTo", today.plusDays(7).toString())
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            System.err.println("football-data: ${response.status}: ${body.take(300)}")
            return cache?.second ?: emptyList()
        }
        json.parseToJsonElement(body).jsonObject["matches"]!!.jsonArray.map { e ->
            val o = e.jsonObject
            val ft = o["score"]?.jsonObject?.get("fullTime")?.jsonObject
            val h = ft?.get("home")?.jsonPrimitive?.intOrNull; val a = ft?.get("away")?.jsonPrimitive?.intOrNull
            Match(o["id"]!!.jsonPrimitive.content, o["competition"]!!.jsonObject["name"]!!.jsonPrimitive.content,
                Team(o["homeTeam"]!!.jsonObject["name"]?.jsonPrimitive?.contentOrNull ?: "TBD"),
                Team(o["awayTeam"]!!.jsonObject["name"]?.jsonPrimitive?.contentOrNull ?: "TBD"),
                o["utcDate"]!!.jsonPrimitive.content,
                when (o["status"]!!.jsonPrimitive.content) { "FINISHED" -> "FINISHED"; "IN_PLAY", "PAUSED" -> "LIVE"; else -> "SCHEDULED" },
                if (h != null && a != null) Score(h, a) else null)
        }.also { cache = System.currentTimeMillis() to it }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        System.err.println("football-data: ${e.message ?: "request failed"}")
        cache?.second ?: emptyList()
    }
}

// ---------- LLM: Google Gemini (set GEMINI_API_KEY) ----------
suspend fun llm(system: String, user: String): String? {
    if (GEMINI_KEY != null) {
        val r = http.post("https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_MODEL:generateContent") {
            header("x-goog-api-key", GEMINI_KEY); contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                putJsonObject("systemInstruction") { putJsonArray("parts") { addJsonObject { put("text", system) } } }
                putJsonArray("contents") { addJsonObject { put("role", "user"); putJsonArray("parts") { addJsonObject { put("text", user) } } } }
            })
        }
        return runCatching { json.parseToJsonElement(r.bodyAsText()).jsonObject["candidates"]!!.jsonArray[0].jsonObject["content"]!!
            .jsonObject["parts"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content }.getOrNull()
    }
    return null
}

// ---------- Rate limit: 30 AI requests / hour / device ----------
val hits = ConcurrentHashMap<String, MutableList<Long>>()
fun allowed(id: String): Boolean {
    val now = System.currentTimeMillis(); val l = hits.getOrPut(id) { mutableListOf() }
    synchronized(l) { l.removeAll { now - it > 3_600_000 }; if (l.size >= 30) return false; l.add(now) }
    return true
}

// ---------- Party storage: Postgres when DATABASE_URL is set, memory otherwise ----------
interface PartyStore {
    fun create(code: String, matchId: String, matchTitle: String, name: String, kickoff: String, creator: String, options: List<String>)
    fun get(code: String): Party?
    fun join(code: String, name: String)
    fun vote(code: String, option: String): Boolean
    fun purge(nowMs: Long)
}
fun kickoffMs(k: String) = runCatching { Instant.parse(k).toEpochMilli() }.getOrDefault(System.currentTimeMillis())

class MemoryStore : PartyStore {
    private class Row(val p: Party, val ms: Long, val members: MutableList<String>, val votes: MutableMap<String, Int>)
    private val rows = ConcurrentHashMap<String, Row>()
    override fun create(code: String, matchId: String, matchTitle: String, name: String, kickoff: String, creator: String, options: List<String>) {
        rows[code] = Row(Party(code, matchId, matchTitle, name, kickoff, emptyList(), emptyMap()), kickoffMs(kickoff),
            mutableListOf(creator), options.associateWith { 0 }.toMutableMap())
    }
    override fun get(code: String) = rows[code]?.let { synchronized(it) { it.p.copy(members = it.members.toList(), votes = it.votes.toMap()) } }
    override fun join(code: String, name: String) { rows[code]?.let { synchronized(it) { if (name !in it.members) it.members.add(name) } } }
    override fun vote(code: String, option: String): Boolean { val r = rows[code] ?: return false
        synchronized(r) { if (option !in r.votes) return false; r.votes[option] = r.votes[option]!! + 1 }; return true }
    override fun purge(nowMs: Long) { rows.entries.removeIf { it.value.ms < nowMs - 48 * 3_600_000L } }
}

class PgStore(url: String, user: String?, pass: String?) : PartyStore {
    private val ds = HikariDataSource(HikariConfig().apply { jdbcUrl = url; username = user; password = pass; maximumPoolSize = 5 })
    init { ds.connection.use { c -> c.createStatement().use { s ->
        s.execute("CREATE TABLE IF NOT EXISTS parties(code TEXT PRIMARY KEY, match_id TEXT, match_title TEXT, name TEXT, kickoff TEXT, kickoff_ms BIGINT)")
        s.execute("CREATE TABLE IF NOT EXISTS party_members(code TEXT, name TEXT, PRIMARY KEY(code, name))")
        s.execute("CREATE TABLE IF NOT EXISTS party_votes(code TEXT, opt TEXT, votes INT NOT NULL DEFAULT 0, PRIMARY KEY(code, opt))") } } }
    override fun create(code: String, matchId: String, matchTitle: String, name: String, kickoff: String, creator: String, options: List<String>) {
        ds.connection.use { c ->
            c.prepareStatement("INSERT INTO parties VALUES (?,?,?,?,?,?)").use { it.setString(1, code); it.setString(2, matchId); it.setString(3, matchTitle)
                it.setString(4, name); it.setString(5, kickoff); it.setLong(6, kickoffMs(kickoff)); it.executeUpdate() }
            options.forEach { o -> c.prepareStatement("INSERT INTO party_votes(code, opt) VALUES (?,?)").use { it.setString(1, code); it.setString(2, o); it.executeUpdate() } }
        }
        join(code, creator)
    }
    override fun get(code: String): Party? = ds.connection.use { c ->
        val head = c.prepareStatement("SELECT match_id, match_title, name, kickoff FROM parties WHERE code=?").use { st ->
            st.setString(1, code); st.executeQuery().use { rs -> if (rs.next()) listOf(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)) else null } } ?: return null
        val members = c.prepareStatement("SELECT name FROM party_members WHERE code=?").use { st -> st.setString(1, code)
            st.executeQuery().use { rs -> buildList { while (rs.next()) add(rs.getString(1)) } } }
        val votes = c.prepareStatement("SELECT opt, votes FROM party_votes WHERE code=?").use { st -> st.setString(1, code)
            st.executeQuery().use { rs -> buildMap { while (rs.next()) put(rs.getString(1), rs.getInt(2)) } } }
        Party(code, head[0], head[1], head[2], head[3], members, votes)
    }
    override fun join(code: String, name: String) { ds.connection.use { c ->
        c.prepareStatement("INSERT INTO party_members VALUES (?,?) ON CONFLICT DO NOTHING").use { it.setString(1, code); it.setString(2, name); it.executeUpdate() } } }
    override fun vote(code: String, option: String): Boolean = ds.connection.use { c ->
        c.prepareStatement("UPDATE party_votes SET votes = votes + 1 WHERE code=? AND opt=?").use { it.setString(1, code); it.setString(2, option); it.executeUpdate() } > 0 }
    override fun purge(nowMs: Long) { ds.connection.use { c ->
        val cutoff = nowMs - 48 * 3_600_000L
        listOf("party_members", "party_votes").forEach { t ->
            c.prepareStatement("DELETE FROM $t WHERE code IN (SELECT code FROM parties WHERE kickoff_ms < ?)").use { it.setLong(1, cutoff); it.executeUpdate() } }
        c.prepareStatement("DELETE FROM parties WHERE kickoff_ms < ?").use { it.setLong(1, cutoff); it.executeUpdate() } } }
}

fun lang(code: String) = langName[code] ?: "English"
fun clean(s: String) = s.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()

fun main() {
    val store: PartyStore = System.getenv("DATABASE_URL")?.let { PgStore(it, System.getenv("DB_USER"), System.getenv("DB_PASSWORD")) } ?: MemoryStore()
    CoroutineScope(Dispatchers.Default).launch { while (true) { runCatching { store.purge(System.currentTimeMillis()) }; delay(3_600_000) } }
    val port = System.getenv("PORT")?.toIntOrNull() ?: System.getenv("SERVER_PORT")?.toIntOrNull() ?: 8080

    embeddedServer(Netty, port = port) {
        install(ServerContentNegotiation) { json(json) }
        routing {
            get("/") { call.respondText("Matchday backend OK") }
            get("/matches") { call.respond(fixtures()) }
            route("/ai") {
                intercept(ApplicationCallPipeline.Plugins) {
                    val id = call.request.header("X-Device-Id") ?: call.request.local.remoteHost
                    if (!allowed(id)) { call.respond(HttpStatusCode.TooManyRequests, ErrorBody("rate_limited")); finish() }
                }
                suspend fun ApplicationCall.ai(system: String, user: String) {
                    val t = llm(system, user)
                    if (t == null) respond(HttpStatusCode.BadGateway, ErrorBody("ai_unavailable")) else respond(AiText(t.trim()))
                }
                post("/pundit") {
                    val r = call.receive<PunditReq>()
                    val m = fixtures().find { it.id == r.matchId } ?: return@post call.respond(HttpStatusCode.NotFound, ErrorBody("match_not_found"))
                    val facts = "Competition: ${m.competition}\nHome: ${m.home.name}\nAway: ${m.away.name}\nKickoff: ${m.kickoff}\nStatus: ${m.status}\nScore: ${m.score?.let { "${it.home}-${it.away}" } ?: "unknown"}"
                    call.ai("Using only the facts below, write a ${r.kind} in the voice of ${r.voice.lowercase().replace('_', ' ')}, in ${lang(r.language)}, under 150 words. If a fact is missing, do not guess it.", facts)
                }
                post("/explain") {
                    val r = call.receive<ExplainReq>()
                    call.ai("Explain for a football beginner in ${lang(r.language)} in under 120 words." + if (r.simpler) " Use shorter sentences and one everyday analogy." else "", r.question.take(200))
                }
                post("/trivia") {
                    val r = call.receive<TriviaReq>()
                    val sys = "Write exactly 10 multiple-choice football trivia questions in ${lang(r.language)}. Respond with ONLY a JSON array, no markdown. Each item: {\"text\":string,\"options\":[4 strings],\"correctIndex\":0-3,\"explanation\":string explaining why the answer is correct}. Only use facts you are sure about."
                    repeat(2) {
                        val parsed = llm(sys, "Topic: ${r.topic.take(100)}")?.let { raw ->
                            runCatching { json.decodeFromString<List<TriviaQuestion>>(clean(raw)) }.getOrNull() }
                        if (parsed != null && parsed.size == 10 && parsed.all { it.options.size == 4 && it.correctIndex in 0..3 }) return@post call.respond(parsed)
                    }
                    call.respond(HttpStatusCode.BadGateway, ErrorBody("ai_unavailable"))
                }
                post("/recap") {
                    val r = call.receive<RecapReq>()
                    val entries = r.entries.take(60).joinToString("\n") { "- ${it.matchTitle.take(80)} | rating ${it.rating}/5 | ${it.note.take(300)}" }
                    call.ai("Write a short, fun season recap in ${lang(r.language)} (under 200 words) from the fan journal entries below. Summarize only the entries provided; do not add matches that were not logged.", entries)
                }
                post("/invite") {
                    val r = call.receive<InviteReq>()
                    call.ai("Write a short watch-party invite message (under 60 words) in ${lang(r.language)} with a ${r.tone.take(30)} tone. Do not invent times or places.", "Match: ${r.matchTitle.take(100)}\nParty: ${r.partyName.take(60)}")
                }
            }
            post("/parties") {
                val n = call.receive<NewParty>()
                val m = fixtures().find { it.id == n.matchId } ?: return@post call.respond(HttpStatusCode.NotFound, ErrorBody("match_not_found"))
                val opts = n.options.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(6)
                if (opts.size < 2 || n.name.isBlank() || n.creator.isBlank()) return@post call.respond(HttpStatusCode.BadRequest, ErrorBody("invalid_party"))
                val code = (1..5).map { "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".random() }.joinToString("")
                store.create(code, m.id, "${m.home.name} vs ${m.away.name}", n.name.take(40), m.kickoff, n.creator.take(30), opts)
                call.respond(store.get(code)!!)
            }
            get("/parties/{code}") { store.get(call.parameters["code"]!!.uppercase())?.let { call.respond(it) } ?: call.respond(HttpStatusCode.NotFound, ErrorBody("not_found")) }
            post("/parties/{code}/join") {
                val code = call.parameters["code"]!!.uppercase(); val j = call.receive<JoinReq>()
                if (store.get(code) == null || j.name.isBlank()) return@post call.respond(HttpStatusCode.NotFound, ErrorBody("not_found"))
                store.join(code, j.name.take(30)); call.respond(store.get(code)!!)
            }
            post("/parties/{code}/vote") {
                val code = call.parameters["code"]!!.uppercase(); val v = call.receive<VoteReq>()
                if (!store.vote(code, v.option)) return@post call.respond(HttpStatusCode.NotFound, ErrorBody("not_found"))
                call.respond(store.get(code)!!)
            }
        }
    }.start(wait = true)
}