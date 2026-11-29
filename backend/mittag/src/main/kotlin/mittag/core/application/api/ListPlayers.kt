package mittag.core.application.api

import mittag.core.domain.Actor
import mittag.core.domain.Player

/**
 * Inbound port: the Players of one Circle, sorted by name case-insensitively. Allowed for a Shared Login of
 * that Circle, the Owner and its Circle Admins; anyone else is refused as forbidden.
 */
interface ListPlayers {

    fun list(actor: Actor, slug: String): List<Player>
}
