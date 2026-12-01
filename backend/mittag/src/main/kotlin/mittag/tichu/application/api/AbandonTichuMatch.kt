package mittag.tichu.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId

/**
 * Inbound port: ends the running Tichu Match [playId] of the Circle with [slug] as Abandoned, stopped before the Target
 * with no winner. The Play is finished now; its last activity stays. Needs a running Match. Refused unless the actor is a
 * Shared Login of that Circle, its Owner or its Circle Admin.
 */
interface AbandonTichuMatch {

    fun abandon(actor: Actor, slug: String, playId: PlayId): TichuMatchProgress
}
