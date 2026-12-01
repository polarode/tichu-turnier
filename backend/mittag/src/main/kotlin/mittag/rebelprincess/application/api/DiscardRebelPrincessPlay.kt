package mittag.rebelprincess.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId

/**
 * Inbound port: discards the running Rebel Princess Play [playId] of the Circle with [slug]. A Play with no Round is deleted,
 * and [Result.Discarded] is answered. A Play with Rounds is abandoned, its finish is stamped now, and [Result.Abandoned]
 * carries its progress, which names no winner. Refused unless the actor is a Shared Login of that Circle, its Owner or its
 * Circle Admin.
 */
interface DiscardRebelPrincessPlay {

    fun discard(actor: Actor, slug: String, playId: PlayId): Result

    /** The outcome of [discard]: the Play was abandoned with its progress, or deleted with nothing played. */
    sealed interface Result {
        data class Abandoned(val progress: RebelPrincessPlayProgress) : Result
        data object Discarded : Result
    }
}
