package mittag.rebelprincess.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId

/**
 * Inbound port: the progress of the Rebel Princess Play [playId] in the Circle with [slug]: its status, its participants,
 * each participant's total and average Proposals, and its winners once finished. Refused unless the actor is a Shared
 * Login of that Circle, its Owner or its Circle Admin.
 */
interface GetRebelPrincessPlay {

    fun progress(actor: Actor, slug: String, playId: PlayId): RebelPrincessPlayProgress
}
