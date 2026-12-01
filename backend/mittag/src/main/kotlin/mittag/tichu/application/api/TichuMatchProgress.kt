package mittag.tichu.application.api

import mittag.core.application.api.PlaySeat
import mittag.core.domain.PlayId
import mittag.tichu.domain.MatchStatus
import mittag.tichu.domain.MatchTotals
import java.time.Instant

/**
 * The progress of a Tichu Match (glossary: Match): its Play, its [target], its [status] and, once Won, the
 * [winningSide] (0 or 1). [totals] are the two Sides' totals over all Games, [isTie] whether they are equal at or past
 * the target, derived and never stored. [games] are in number order. [startedAt], [lastActivityAt] and [finishedAt]
 * are the Play's; [finishedAt] is null while the Match is running. [lineUp] is the Match's start line-up: the Play's
 * seats 0 to 3 in seat order, Players under their current names. Substitutes in seats 4 and up are not in it.
 */
data class TichuMatchProgress(
    val playId: PlayId,
    val target: Int,
    val status: MatchStatus,
    val winningSide: Int?,
    val totals: MatchTotals,
    val isTie: Boolean,
    val startedAt: Instant,
    val lastActivityAt: Instant,
    val finishedAt: Instant?,
    val lineUp: List<PlaySeat>,
    val games: List<MatchGame>,
)

/**
 * One Game of a Match as recorded: its [number] within the Match, when it was [recordedAt], whether it was a Beschiss,
 * whether a team won a double win (tichu-core's rule, as a Standalone Game shows it), and its two teams as a Standalone
 * Game reports them.
 */
data class MatchGame(
    val number: Int,
    val recordedAt: Instant,
    val beschiss: Boolean,
    val doubleWin: Boolean,
    val teams: List<RecordedTeam>,
)
