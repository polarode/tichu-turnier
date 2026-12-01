package mittag.rebelprincess.infra.persistence

import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import mittag.core.domain.PlayId
import mittag.rebelprincess.domain.RebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayStatus
import mittag.rebelprincess.domain.RecordedRound

/**
 * Persistence model for the row of a [RebelPrincessPlay], keyed by its Play. The Play's own row sits in the core `plays`
 * table; this row holds the Rebel Princess status. The Rounds are rows of [RebelPrincessRoundEntity].
 */
@Entity
@Table(name = "rebel_princess_plays")
class RebelPrincessPlayEntity(
    @Id
    val playId: String,
    @Enumerated(EnumType.STRING)
    val status: RebelPrincessPlayStatus,
) {
    /** The Play as the domain holds it, with the [rounds] read for it. */
    fun toDomain(rounds: List<RecordedRound>): RebelPrincessPlay =
        RebelPrincessPlay(playId = PlayId(playId), status = status, rounds = rounds)

    companion object {
        fun from(play: RebelPrincessPlay): RebelPrincessPlayEntity =
            RebelPrincessPlayEntity(playId = play.playId.value, status = play.status)
    }
}
