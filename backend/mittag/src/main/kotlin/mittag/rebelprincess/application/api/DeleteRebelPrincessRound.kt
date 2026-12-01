package mittag.rebelprincess.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId

/**
 * Inbound port: deletes the Round numbered [number] from the running Rebel Princess Play [playId] in the Circle with [slug].
 * The Rounds after it are renumbered down by one. Refused unless the actor is a Shared Login of that Circle, its Owner or its
 * Circle Admin.
 */
interface DeleteRebelPrincessRound {

    fun delete(actor: Actor, slug: String, playId: PlayId, number: Int): RebelPrincessPlayProgress
}
