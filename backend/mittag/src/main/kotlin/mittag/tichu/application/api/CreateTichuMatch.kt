package mittag.tichu.application.api

import mittag.core.application.api.SeatHolder
import mittag.core.domain.Actor

/**
 * Inbound port: creates a Tichu Match in the Circle with [Command.slug] (ADR 0005). The Match is a Play of Game Type
 * TICHU, running with no Games; its [Command.target] is a multiple of 50 from 100 to 10000. The four [Command.seats] are
 * in seat order and become the Play's participants. Refused unless the actor is a Shared Login of that Circle, its
 * Owner or its Circle Admin.
 */
interface CreateTichuMatch {

    fun create(command: Command): TichuMatchProgress

    /** [seats] holds exactly four seats in seat order; each names a Player id or a Guest name, not both. */
    data class Command(
        val actor: Actor,
        val slug: String,
        val target: Int,
        val seats: List<SeatHolder>,
    )
}
