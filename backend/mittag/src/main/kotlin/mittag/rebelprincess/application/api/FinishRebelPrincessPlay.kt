package mittag.rebelprincess.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId

/**
 * Inbound port: finishes the running Rebel Princess Play [playId] of the Circle with [slug]: it needs at least one Round.
 * The Play is finished now and its last activity does not move. Refused unless the actor is a Shared Login of that Circle,
 * its Owner or its Circle Admin.
 */
interface FinishRebelPrincessPlay {

    fun finish(actor: Actor, slug: String, playId: PlayId): RebelPrincessPlayProgress
}
