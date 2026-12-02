package com.matchday.domain
import kotlinx.serialization.Serializable

@Serializable data class Team(val name: String)
@Serializable data class Score(val home: Int, val away: Int)
enum class MatchStatus { SCHEDULED, LIVE, FINISHED }
@Serializable data class Match(
    val id: String, val competition: String, val home: Team, val away: Team,
    val kickoff: String, val status: MatchStatus, val score: Score? = null,
) { val title get() = "${home.name} vs ${away.name}" }

enum class Voice(val label: String) {
    HYPE("Hype commentator"), ANALYST("Tactical analyst"), FRIEND("Casual friend"), KID_FRIENDLY("Kid-friendly")
}
enum class ContentLang(val label: String) { EN("English"), DE("Deutsch"), ES("Español"), FR("Français") }

@Serializable data class JournalEntry(val id: Long, val matchTitle: String, val rating: Int, val note: String, val createdAt: Long)
@Serializable data class TriviaQuestion(val text: String, val options: List<String>, val correctIndex: Int, val explanation: String)
@Serializable data class Party(
    val code: String, val matchId: String, val matchTitle: String, val name: String,
    val kickoff: String, val members: List<String>, val votes: Map<String, Int>,
)

@Serializable data class PunditRequest(val matchId: String, val kind: String, val voice: String, val language: String)
@Serializable data class ExplainRequest(val question: String, val language: String, val simpler: Boolean)
@Serializable data class TriviaRequest(val topic: String, val language: String)
@Serializable data class RecapEntry(val matchTitle: String, val rating: Int, val note: String)
@Serializable data class RecapRequest(val entries: List<RecapEntry>, val language: String)
@Serializable data class InviteRequest(val matchTitle: String, val partyName: String, val tone: String, val language: String)
@Serializable data class NewParty(val matchId: String, val name: String, val creator: String, val options: List<String>)
@Serializable data class JoinRequest(val name: String)
@Serializable data class VoteRequest(val option: String)
@Serializable data class AiText(val text: String)
