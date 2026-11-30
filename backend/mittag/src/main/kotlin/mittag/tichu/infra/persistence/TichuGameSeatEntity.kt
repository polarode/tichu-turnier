package mittag.tichu.infra.persistence

import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuSeat
import mittag.tichu.domain.seatNumber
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
    val playId: String = "",
    val seat: Int = 0,
) : Serializable

/**
 * Persistence model for one seat of a [TichuGame]: its finish position (null for a double win), its call and its
 * bombs. The database ties the row to the Play's participant of the same seat.
 */
@Entity
@Table(name = "tichu_game_seats")
@IdClass(TichuGameSeatKey::class)
class TichuGameSeatEntity(
    @Id
    val playId: String,
    @Id
    val seat: Int,
    val position: Int?,
    @Enumerated(EnumType.STRING)
    val call: TichuCall,
    val bombs: Int,
) {
    fun toDomain(): TichuSeat = TichuSeat(seat, position, call, bombs)

    companion object {
        /** The seats of a Game as one row each; a seat's number comes from its team and its place in the team. */
        fun allFrom(game: TichuGame): List<TichuGameSeatEntity> = game.teams.flatMapIndexed { teamIndex, team ->
            team.seats.mapIndexed { seatIndex, seat ->
                TichuGameSeatEntity(game.playId.value, seatNumber(teamIndex, seatIndex), seat.position, seat.call, seat.bombs)
            }
        }
    }
}
