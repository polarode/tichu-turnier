package mittag.tichu.infra.persistence

import mittag.tichu.domain.GuestOccupant
import mittag.tichu.domain.PlayerOccupant
import mittag.tichu.domain.SeatOccupant
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuSeat
import mittag.tichu.domain.seatNumber
import mittag.core.domain.PlayerId
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.Table
import tichu.rules.TichuCall
import java.io.Serializable

/** The composite key of a [TichuGameSeatEntity]: one row per seat of a Tichu Game. */
data class TichuGameSeatKey(
    val gameId: String = "",
    val seat: Int = 0,
) : Serializable

/**
 * Persistence model for one seat of a [TichuGame]: who sat there, its finish position (null for a double win), its
 * call and its bombs. The seat names its Player or its Guest directly; the database checks that exactly one is set.
 */
@Entity
@Table(name = "tichu_game_seats")
@IdClass(TichuGameSeatKey::class)
class TichuGameSeatEntity(
    @Id
    val gameId: String,
    @Id
    val seat: Int,
    val playerId: String?,
    val guestName: String?,
    val position: Int?,
    @Enumerated(EnumType.STRING)
    val call: TichuCall,
    val bombs: Int,
) {
    fun toDomain(): TichuSeat = TichuSeat(seat, occupant(), position, call, bombs)

    /** The occupant as the domain sees it; the database check guarantees exactly one of the two is set. */
    private fun occupant(): SeatOccupant {
        val player = playerId
        if (player != null) return PlayerOccupant(PlayerId(player))
        return GuestOccupant(checkNotNull(guestName) { "Seat $seat of game $gameId has neither a Player nor a Guest" })
    }

    companion object {
        /** The seats of a Game as one row each; a seat's number comes from its team and its place in the team. */
        fun allFrom(game: TichuGame): List<TichuGameSeatEntity> = game.teams.flatMapIndexed { teamIndex, team ->
            team.seats.mapIndexed { seatIndex, seat ->
                val (playerId, guestName) = when (val occupant = seat.occupant) {
                    is PlayerOccupant -> occupant.playerId.value to null
                    is GuestOccupant -> null to occupant.guestName
                }
                TichuGameSeatEntity(
                    gameId = game.id.value,
                    seat = seatNumber(teamIndex, seatIndex),
                    playerId = playerId,
                    guestName = guestName,
                    position = seat.position,
                    call = seat.call,
                    bombs = seat.bombs,
                )
            }
        }
    }
}
