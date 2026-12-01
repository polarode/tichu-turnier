package mittag.tichu.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId

/**
 * Inbound port: returns the finished Tichu Match [playId] of the Circle with [slug] to running, clearing its winner and
 * keeping its Games. The Play is unfinished again; its last activity stays. Needs a finished Match. Owner-only: refused
 * with FORBIDDEN for any other actor, after the Circle access check. Won is checked again at the next saved Game.
 */
interface ReopenTichuMatch {

    fun reopen(actor: Actor, slug: String, playId: PlayId): TichuMatchProgress
}
