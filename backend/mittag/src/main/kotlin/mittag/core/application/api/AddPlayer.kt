package mittag.core.application.api

import mittag.core.domain.Actor
import mittag.core.domain.Player

/**
 * Inbound port: creates a Player and gives it a Circle Membership in the Circle with [slug], in one step.
 * The name is normalized and checked here: it must be 1 to 40 characters and not taken in any Circle,
 * whatever its case or spacing. Same access as [ListPlayers].
 */
interface AddPlayer {

    fun add(actor: Actor, slug: String, name: String?): Player
}
