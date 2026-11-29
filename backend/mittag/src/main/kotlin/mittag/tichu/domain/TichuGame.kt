package mittag.tichu.domain

import mittag.core.domain.PlayId
import tichu.rules.TichuCall

/** The Game Type id of Tichu, as stored on its [mittag.core.domain.Play]. */
const val TICHU_GAME_TYPE = "TICHU"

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
