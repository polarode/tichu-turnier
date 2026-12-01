package mittag.rebelprincess.application.api

import mittag.core.application.api.SeatHolder
import mittag.core.domain.Actor

/**
 * Inbound port: starts a Rebel Princess Play in the Circle with [Command.slug] (ADR 0005). The Play is running with no
 * Rounds. Its [Command.seats] are the first line-up, 3 to 6 seats in seat order, and become the Play's participants.
 * Refused unless the actor is a Shared Login of that Circle, its Owner or its Circle Admin.
 */
interface StartRebelPrincessPlay {

    fun start(command: Command): RebelPrincessPlayProgress

    /** [seats] holds 3 to 6 seats in seat order; each names a Player id or a Guest name, not both. */
    data class Command(
        val actor: Actor,
        val slug: String,
        val seats: List<SeatHolder>,
    )
}
