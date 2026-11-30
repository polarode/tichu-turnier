package mittag.tichu.domain

import mittag.core.domain.GameType
import mittag.core.domain.PlayId
import tichu.rules.GameFacts
import tichu.rules.PlayerFacts
import tichu.rules.TeamFacts
import tichu.rules.TichuCall

/** The Game Type id of Tichu, as stored on its [mittag.core.domain.Play]. */
const val TICHU_GAME_TYPE = "TICHU"

/** The Game Type of Tichu: the bean that registers it and the key its details source answers to. */
val TICHU: GameType = GameType(TICHU_GAME_TYPE)

/** The seat number of seat [seatInTeam] (0 or 1) of team [team] (0 or 1): team 0 holds seats 0 and 1, team 1 seats 2 and 3. */
fun seatNumber(team: Int, seatInTeam: Int): Int = 2 * team + seatInTeam

/** The team a seat number belongs to, the inverse of [seatNumber]. */
fun teamOfSeat(seat: Int): Int = seat / 2

/**
 * The recorded facts of one Tichu Game (glossary: Game), pointing to its Play by [playId]: the Play holds who
 * played and when, this holds what was scored. [teams] are the two teams in order, each with its two seats in
 * seat order. Scores are not stored; tichu-core derives them.
 */
data class TichuGame(
    val playId: PlayId,
    val beschiss: Boolean,
    val teams: List<TichuTeam>,
)

/** One team of a [TichuGame]: its card points before bonuses and its two seats. */
data class TichuTeam(
    val baseScore: Int,
    val seats: List<TichuSeat>,
)

/** One seat of a [TichuGame]: its Play seat number (0 to 3), finish [position], [call] and [bombs]. */
data class TichuSeat(
    val seat: Int,
    val position: Int?,
    val call: TichuCall,
    val bombs: Int,
)

/** The tichu-core facts of a Game with [beschiss] and its two [teams], team 0 first, each with its seats in seat order. */
fun gameFacts(beschiss: Boolean, teams: List<TichuTeam>): GameFacts = GameFacts(
    first = teams[0].toFacts(),
    second = teams[1].toFacts(),
    beschiss = beschiss,
)

/** The tichu-core facts of this Game, as [gameFacts] builds them for the Game it was recorded as. */
fun TichuGame.toFacts(): GameFacts = gameFacts(beschiss, teams)

private fun TichuTeam.toFacts(): TeamFacts = TeamFacts(baseScore, seats[0].toPlayerFacts(), seats[1].toPlayerFacts())

private fun TichuSeat.toPlayerFacts(): PlayerFacts = PlayerFacts(position, call, bombs)
