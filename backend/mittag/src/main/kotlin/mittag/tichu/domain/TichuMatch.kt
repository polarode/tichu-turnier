package mittag.tichu.domain

import mittag.core.domain.PlayId
import mittag.tichu.vocabulary.MatchStateException
import tichu.rules.GameScore

/** The state of a [TichuMatch] (glossary: Match): still running, won by a Side, drawn on a tie or abandoned. */
enum class MatchStatus { RUNNING, WON, DRAW, ABANDONED }

/**
 * The totals of a Match's two Sides (glossary: Side). Side 0 holds seats 0 and 1, Side 1 seats 2 and 3, the same as
 * the team index of [teamOfSeat].
 */
data class MatchTotals(val side0: Int, val side1: Int)

/**
 * A Tichu Match (glossary: Match, ADR 0005), the Tichu part of a Play: its [target] (glossary: Target), its
 * [status] and, once Won, the [winningSide] (0 or 1). The Match is a plain value; the use cases store it.
 */
data class TichuMatch(
    val playId: PlayId,
    val target: Int,
    val status: MatchStatus,
    val winningSide: Int?,
) {

    /** Throws [MatchStateException] unless the Match is running, so a Game can be recorded into it. */
    fun requireRunning() {
        if (status != MatchStatus.RUNNING) {
            throw MatchStateException("The Match is ${status.name.lowercase()}, so it takes no more Games")
        }
    }

    /** Whether [totals] are a tie a Draw can end: the Match is running, both Sides are equal and at or past the Target. */
    fun isTie(totals: MatchTotals): Boolean =
        status == MatchStatus.RUNNING && totals.side0 == totals.side1 && totals.side0 >= target

    /**
     * The Match after a Game that leaves [totals]: Won by the higher Side when that Side is at or past the Target
     * and the totals differ; otherwise unchanged, a tie included.
     */
    fun afterGame(totals: MatchTotals): TichuMatch {
        requireRunning()
        val leader = maxOf(totals.side0, totals.side1)
        if (leader < target || totals.side0 == totals.side1) return this
        val winner = if (totals.side0 > totals.side1) 0 else 1
        return copy(status = MatchStatus.WON, winningSide = winner)
    }

    /** The Match ended before the Target, with no winner. Needs a running Match. */
    fun abandon(): TichuMatch {
        requireRunning()
        return copy(status = MatchStatus.ABANDONED, winningSide = null)
    }

    /** The Match ended on a tie the players chose to stop on. Needs a tie, see [isTie]. */
    fun draw(totals: MatchTotals): TichuMatch {
        if (!isTie(totals)) {
            throw MatchStateException("The Match can only be drawn on a tie at or past the target")
        }
        return copy(status = MatchStatus.DRAW, winningSide = null)
    }

    /** Returns a finished Match to running, clearing its winner. Needs a Match that is not running. */
    fun reopen(): TichuMatch {
        if (status == MatchStatus.RUNNING) {
            throw MatchStateException("A running Match cannot be reopened")
        }
        return copy(status = MatchStatus.RUNNING, winningSide = null)
    }
}

/** Whether [target] is a valid Match Target: a multiple of 50 from 100 to 10000. */
fun isValidTarget(target: Int): Boolean = target in 100..10000 && target % 50 == 0

/**
 * The totals of the two Sides over the Game Scores of their Games, one [GameScore] per Game as tichu-core gave it:
 * team 0 is Side 0, team 1 is Side 1. Taking the scores, not the Games, lets a caller score each Game only once.
 */
fun matchTotals(scores: List<GameScore>): MatchTotals = MatchTotals(
    side0 = scores.sumOf { it.first.gameScore },
    side1 = scores.sumOf { it.second.gameScore },
)
