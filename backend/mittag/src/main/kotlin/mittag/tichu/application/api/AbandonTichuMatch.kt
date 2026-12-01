package mittag.tichu.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId

/**
 * Inbound port: ends the running Tichu Match [playId] of the Circle with [slug] as Abandoned, stopped before the Target
 * with no winner. Needs a running Match. Refused unless the actor is a Shared Login of that Circle, its Owner or its
 * Circle Admin.
 *
 * A Match with no Game yet is discarded instead: nothing was played, so its Play is deleted and [Result.Discarded] is
 * answered. A Match with at least one Game is Abandoned, its Play is finished now and its last activity stays, and
 * [Result.Abandoned] carries its progress.
 */
interface AbandonTichuMatch {

    fun abandon(actor: Actor, slug: String, playId: PlayId): Result

    /** The outcome of [abandon]: the Match was Abandoned with its progress, or discarded with its Play deleted. */
    sealed interface Result {
        data class Abandoned(val progress: TichuMatchProgress) : Result
        data object Discarded : Result
    }
}
