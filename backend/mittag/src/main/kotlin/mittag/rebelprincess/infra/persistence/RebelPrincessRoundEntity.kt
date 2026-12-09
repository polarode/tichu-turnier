package mittag.rebelprincess.infra.persistence

import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import mittag.rebelprincess.domain.RecordedRound
import mittag.rebelprincess.domain.RoundCard
import java.time.Instant

/**
 * Persistence model for one recorded Round of a Rebel Princess Play, numbered within its Play. Its id is the Play's id and
 * the number, so a Round keeps its row when the Play is saved again; its seats are rows of [RebelPrincessRoundSeatEntity].
 */
@Entity
@Table(name = "rebel_princess_rounds")
class RebelPrincessRoundEntity(
    @Id
    val id: String,
    val playId: String,
    val roundNumber: Int,
    @Enumerated(EnumType.STRING)
    val roundCard: RoundCard,
    val recordedAt: Instant,
    val beschiss: Boolean,
) {
    companion object {
        /** The id of the Round numbered [number] in the Play [playId]. */
        fun idOf(playId: String, number: Int): String = "$playId-$number"

        fun from(playId: String, round: RecordedRound): RebelPrincessRoundEntity = RebelPrincessRoundEntity(
            id = idOf(playId, round.number),
            playId = playId,
            roundNumber = round.number,
            roundCard = round.card,
            recordedAt = round.recordedAt,
            beschiss = round.beschiss,
        )
    }
}
