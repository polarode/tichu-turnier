package mittag.tichu.domain

import mittag.core.domain.PlayDetails
import tichu.rules.TichuCall

/** Which shape a Tichu Play's details take: one Standalone Game, or a whole Match (ADR 0005). */
enum class TichuPlayKind { STANDALONE, MATCH }

/**
 * The Tichu details of one Play, as the Circle's lists show them. A Standalone Game shows its own Game
 * ([StandaloneTichuPlayDetails]); a Match shows its progress ([MatchTichuPlayDetails]). [kind] tells them apart.
 */
sealed interface TichuPlayDetails : PlayDetails {
    val kind: TichuPlayKind
}

/**
 * The details of a Standalone Game: the beschiss flag, whether a team won a double win, the two teams (team 0, seats 0
 * and 1, first) each with its base score and its Game Score recomputed by tichu-core, and the four seats in seat order
 * with their stored finish, call and bombs.
 */
data class StandaloneTichuPlayDetails(
    val beschiss: Boolean,
    val doubleWin: Boolean,
    val teams: List<TichuTeamDetails>,
    val seats: List<TichuSeatDetails>,
) : TichuPlayDetails {

    override val kind: TichuPlayKind = TichuPlayKind.STANDALONE
}

/**
 * The details of a Match: its [target], [status] and, once Won, [winningSide]; [totals] are the two Sides' totals
 * over its Games; [gameCount] is how many Games it has so far, zero for a Match with none. On the wire the totals are
 * the array `[side0, side1]`, as the Match's progress answers them.
 */
data class MatchTichuPlayDetails(
    val target: Int,
    val status: MatchStatus,
    val winningSide: Int?,
    val totals: MatchTotals,
    val gameCount: Int,
) : TichuPlayDetails {

    override val kind: TichuPlayKind = TichuPlayKind.MATCH
}

/** One team's [baseScore] and its derived [score] (base plus Tichu and Double Win bonuses). */
data class TichuTeamDetails(
    val baseScore: Int,
    val score: Int,
)

/** One seat: its number, its finish [position] (null when it lost a double win), its [call] and its [bombs]. */
data class TichuSeatDetails(
    val seat: Int,
    val position: Int?,
    val call: TichuCall,
    val bombs: Int,
)
