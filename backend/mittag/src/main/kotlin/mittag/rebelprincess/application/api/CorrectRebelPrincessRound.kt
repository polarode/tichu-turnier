package mittag.rebelprincess.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId
import mittag.rebelprincess.domain.RoundCard

/**
 * Inbound port: replaces the card, the Beschiss mark and the seats of the Round numbered [Command.number] in the running
 * Rebel Princess Play [Command.playId] in the Circle with [Command.slug]. The Round keeps its number and its recording time.
 * Refused unless the actor is a Shared Login of that Circle, its Owner or its Circle Admin.
 */
interface CorrectRebelPrincessRound {

    fun correct(command: Command): RebelPrincessPlayProgress

    /**
     * [seats] is the Round's seats as [RecordRebelPrincessRound] takes them: 3 to 6 seats, one holder each. [beschiss] null
     * keeps the mark the Round already carries, so a client that does not know the flag cannot clear it; false clears it.
     */
    data class Command(
        val actor: Actor,
        val slug: String,
        val playId: PlayId,
        val number: Int,
        val card: RoundCard,
        val beschiss: Boolean?,
        val seats: List<RecordRebelPrincessRound.Seat>,
    )
}
