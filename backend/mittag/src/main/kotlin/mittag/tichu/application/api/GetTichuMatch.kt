package mittag.tichu.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId

/**
 * Inbound port: the progress of the Tichu Match [playId] in the Circle with [slug]: its target, status, winning Side,
 * totals, tie flag and Games. Refused unless the actor is a Shared Login of that Circle, its Owner or its Circle Admin.
 */
interface GetTichuMatch {

    fun progress(actor: Actor, slug: String, playId: PlayId): TichuMatchProgress
}
