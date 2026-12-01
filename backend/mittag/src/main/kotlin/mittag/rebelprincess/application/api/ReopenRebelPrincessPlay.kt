package mittag.rebelprincess.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId

/**
 * Inbound port: returns the finished or abandoned Rebel Princess Play [playId] of the Circle with [slug] to running, Owner
 * only. Its Rounds are kept. Refused with forbidden unless the actor is the Owner Account.
 */
interface ReopenRebelPrincessPlay {

    fun reopen(actor: Actor, slug: String, playId: PlayId): RebelPrincessPlayProgress
}
