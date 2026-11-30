package mittag.core.infra.persistence

import mittag.core.domain.GuestParticipant
import mittag.core.domain.PlayId
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayParticipant
import mittag.core.domain.PlayerParticipant
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.Table
import java.io.Serializable

/** The composite key of a [PlayParticipantEntity]: one row per seat of a Play. */
data class PlayParticipantKey(
    val playId: String = "",
    val seat: Int = 0,
) : Serializable

/**
 * Persistence model for one seat of a Play. Keyed by (play, seat); the play id is a plain column, as in
 * [CircleMembershipEntity], so the row stays independent of the Play's entity. Exactly one of [playerId] and
 * [guestName] is set; the database checks it too.
 */
@Entity
@Table(name = "play_participants")
@IdClass(PlayParticipantKey::class)
class PlayParticipantEntity(
    @Id
    val playId: String,
    @Id
    val seat: Int,
    val playerId: String?,
    val guestName: String?,
) {
    /** The seat as the domain sees it; the database check guarantees exactly one of the two is set. */
    fun toDomain(): PlayParticipant {
        val player = playerId
        if (player != null) return PlayerParticipant(seat, PlayerId(player))
        return GuestParticipant(seat, checkNotNull(guestName) { "Seat $seat of play $playId has neither a Player nor a Guest" })
    }

    companion object {
        fun from(playId: PlayId, participant: PlayParticipant): PlayParticipantEntity = when (participant) {
            is PlayerParticipant -> PlayParticipantEntity(playId.value, participant.seat, participant.playerId.value, null)
            is GuestParticipant -> PlayParticipantEntity(playId.value, participant.seat, null, participant.guestName)
        }
    }
}
