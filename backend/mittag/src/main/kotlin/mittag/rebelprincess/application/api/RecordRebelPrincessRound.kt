package mittag.rebelprincess.application.api

import mittag.core.application.api.SeatHolder
import mittag.core.domain.Actor
import mittag.core.domain.PlayId
import mittag.rebelprincess.domain.Princess
import mittag.rebelprincess.domain.RoundCard

/**
 * Inbound port: records one Round into the running Rebel Princess Play [Command.playId] in the Circle with [Command.slug]
 * (glossary: Round). The Round is numbered after the Rounds before it and stamped now; a player who is new to the Play takes
 * the next seat. Refused unless the actor is a Shared Login of that Circle, its Owner or its Circle Admin.
 */
interface RecordRebelPrincessRound {

    fun record(command: Command): RebelPrincessPlayProgress

    /**
     * [seats] holds 3 to 6 seats; each names a Player id or a Guest name, not both, with its Proposals and Princess.
     * [beschiss] flags the Round as a Beschiss, which carries no scoring consequence.
     */
    data class Command(
        val actor: Actor,
        val slug: String,
        val playId: PlayId,
        val card: RoundCard,
        val beschiss: Boolean,
        val seats: List<Seat>,
    )

    data class Seat(
        val holder: SeatHolder,
        val proposals: Int,
        val princess: Princess?,
    )
}
