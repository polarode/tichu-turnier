package mittag.tichu.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId

/**
 * Inbound port: ends the running Tichu Match [playId] of the Circle with [slug] as a Draw, the players' choice to stop on
 * a tie at or past the Target. The Play is finished now; its last activity stays. Needs a running Match with the tie
 * flag. Refused unless the actor is a Shared Login of that Circle, its Owner or its Circle Admin.
 */
interface DrawTichuMatch {

    fun draw(actor: Actor, slug: String, playId: PlayId): TichuMatchProgress
}
