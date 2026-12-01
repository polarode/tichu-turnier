package mittag.rebelprincess.infra.persistence

import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.Table
import mittag.rebelprincess.domain.Princess
import mittag.rebelprincess.domain.RoundSeat
import java.io.Serializable

/** The composite key of a [RebelPrincessRoundSeatEntity]: one row per seated player of a Round. */
data class RebelPrincessRoundSeatKey(
    val roundId: String = "",
    val playSeat: Int = 0,
) : Serializable

/**
 * Persistence model for one seated player of a Round: the Play seat they sat in, their Proposals and the Princess they named,
 * if any. The seat points at the Play's participant of that seat, so the database checks that the person is in the Play.
 */
@Entity
@Table(name = "rebel_princess_round_seats")
@IdClass(RebelPrincessRoundSeatKey::class)
class RebelPrincessRoundSeatEntity(
    @Id
    val roundId: String,
    val playId: String,
    @Id
    val playSeat: Int,
    val proposals: Int,
    @Enumerated(EnumType.STRING)
    val princess: Princess?,
) {
    fun toDomain(): RoundSeat = RoundSeat(playSeat = playSeat, proposals = proposals, princess = princess)

    companion object {
        fun allFrom(playId: String, roundId: String, seats: List<RoundSeat>): List<RebelPrincessRoundSeatEntity> =
            seats.map { seat ->
                RebelPrincessRoundSeatEntity(
                    roundId = roundId,
                    playId = playId,
                    playSeat = seat.playSeat,
                    proposals = seat.proposals,
                    princess = seat.princess,
                )
            }
    }
}
