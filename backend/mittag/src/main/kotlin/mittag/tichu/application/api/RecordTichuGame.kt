package mittag.tichu.application.api

import mittag.core.application.api.SeatHolder
import mittag.core.domain.Actor
import mittag.core.domain.PlayId
import mittag.core.domain.Player
import tichu.rules.TichuCall
import java.time.Instant

/**
 * Inbound port: records a Standalone Tichu Game in the Circle with [RecordTichuGame.Command.slug]. The Game is
 * a Play of Game Type TICHU with its line-up in seat order, and its scores are derived by tichu-core. Refused
 * unless the actor is a Shared Login of that Circle, its Owner or its Circle Admin.
 */
interface RecordTichuGame {

    fun record(command: Command): RecordedTichuGame

    /** [teams] holds exactly two teams of two seats; each seat names a Player id or a Guest name, not both. */
    data class Command(
        val actor: Actor,
        val slug: String,
        val beschiss: Boolean,
        val teams: List<Team>,
    )

    data class Team(
        val baseScore: Int,
        val seats: List<Seat>,
    )

    /** One seat's holder, and what the seat did in the Game: its finish [position], [call] and [bombs]. */
    data class Seat(
        val holder: SeatHolder,
        val position: Int?,
        val call: TichuCall,
        val bombs: Int,
    )
}

/** The stored Game as recorded: its Play id, start time, and both teams with their derived scores. */
data class RecordedTichuGame(
    val playId: PlayId,
    val startedAt: Instant,
    val beschiss: Boolean,
    val teams: List<RecordedTeam>,
)

/** One team of a [RecordedTichuGame]: its base score and derived [score] (base plus bonuses). */
data class RecordedTeam(
    val baseScore: Int,
    val score: Int,
    val seats: List<RecordedSeat>,
)

/** One seat of a [RecordedTichuGame]: the [player] (null for a Guest) or the normalized [guestName]. */
data class RecordedSeat(
    val seat: Int,
    val player: Player?,
    val guestName: String?,
    val position: Int?,
    val call: TichuCall,
    val bombs: Int,
)
