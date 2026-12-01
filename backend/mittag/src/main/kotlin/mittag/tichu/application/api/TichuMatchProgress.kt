package mittag.tichu.application.api

import mittag.core.domain.PlayId
import mittag.tichu.domain.MatchStatus
import mittag.tichu.domain.MatchTotals
import java.time.Instant

/**
 * The progress of a Tichu Match (glossary: Match): its Play, its [target], its [status] and, once Won, the
 * [winningSide] (0 or 1). [totals] are the two Sides' totals over all Games, [isTie] whether they are equal at or past
 * the target, derived and never stored. [games] are in number order. [startedAt], [lastActivityAt] and [finishedAt]
 * are the Play's; [finishedAt] is null while the Match is running.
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
    val games: List<MatchGame>,
)

/**
 * One Game of a Match as recorded: its [number] within the Match, when it was [recordedAt], whether it was a Beschiss,
 * and its two teams as a Standalone Game reports them.
 */
data class MatchGame(
    val number: Int,
    val recordedAt: Instant,
    val beschiss: Boolean,
    val teams: List<RecordedTeam>,
)
