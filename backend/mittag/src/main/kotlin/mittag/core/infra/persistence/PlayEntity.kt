package mittag.core.infra.persistence

import mittag.core.domain.Play
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * Persistence model for the row of a [Play]. Its participants are separate rows, see [PlayParticipantEntity]: a
 * Play is saved as this row plus its participants, in one transaction, by [JpaPlayRepository].
 */
@Entity
@Table(name = "plays")
class PlayEntity(
    @Id
    val id: String,
    val circleId: String,
    val gameType: String,
    val startedAt: Instant,
) {
    companion object {
        fun from(play: Play): PlayEntity = PlayEntity(
            id = play.id.value,
            circleId = play.circleId.value,
            gameType = play.gameType,
            startedAt = play.startedAt,
        )
    }
}
