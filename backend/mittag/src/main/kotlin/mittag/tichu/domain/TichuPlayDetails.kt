package mittag.tichu.domain

import mittag.core.domain.PlayDetails

/**
 * The Tichu details of one Play, as the Circle's lists show them: the beschiss flag and the two teams, team 0 (seats 0
 * and 1) first, each with its base score and its Game Score recomputed by tichu-core from the stored facts.
 */
data class TichuPlayDetails(
    val beschiss: Boolean,
    val teams: List<TichuTeamDetails>,
) : PlayDetails

/** One team's [baseScore] and its derived [score] (base plus Tichu and Double Win bonuses). */
data class TichuTeamDetails(
    val baseScore: Int,
    val score: Int,
)
