package mittag.core.infra.rest

import mittag.core.application.api.LatestGuest
import mittag.core.application.api.LatestPlay
import mittag.core.application.api.LatestPlayParticipant
import mittag.core.application.api.LatestPlayer
import java.time.Instant

/**
 * Wire body of `GET /api/circles/{slug}/plays/latest`: the Circle's latest Play of one Game Type, its seats in seat
 * order. Answered as 204 with no body when the Circle has no Play of that type.
 */
data class LatestPlayDto(
    val playId: String,
    val startedAt: Instant,
    val participants: List<LatestPlayParticipantDto>,
)

/** One seat: [playerId] and [name] for a Player, [guestName] for a Guest; the other members are null. */
data class LatestPlayParticipantDto(
    val seat: Int,
    val playerId: String?,
    val name: String?,
    val guestName: String?,
)

internal fun LatestPlay.toDto() = LatestPlayDto(
    playId = playId.value,
    startedAt = startedAt,
    participants = participants.map { it.toDto() },
)

/** The wire shape is flat: a Player seat fills [LatestPlayParticipantDto.playerId] and name, a Guest seat its guest name. */
private fun LatestPlayParticipant.toDto(): LatestPlayParticipantDto = when (this) {
    is LatestPlayer -> LatestPlayParticipantDto(seat = seat, playerId = playerId.value, name = name, guestName = null)
    is LatestGuest -> LatestPlayParticipantDto(seat = seat, playerId = null, name = null, guestName = guestName)
}
