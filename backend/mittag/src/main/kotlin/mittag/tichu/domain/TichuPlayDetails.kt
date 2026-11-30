package mittag.tichu.domain

import mittag.core.domain.PlayDetails
import tichu.rules.TichuCall

/**
 * The Tichu details of one Play, as the Circle's lists show them: the beschiss flag, whether a team won a double win,
 * the two teams (team 0, seats 0 and 1, first) each with its base score and its Game Score recomputed by tichu-core,
 * and the four seats in seat order with their stored finish, call and bombs.
 */
data class TichuPlayDetails(
    val beschiss: Boolean,
    val doubleWin: Boolean,
    val teams: List<TichuTeamDetails>,
    val seats: List<TichuSeatDetails>,
) : PlayDetails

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
