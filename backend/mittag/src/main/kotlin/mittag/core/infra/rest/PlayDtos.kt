package mittag.core.infra.rest

import mittag.core.application.api.GuestSeat
import mittag.core.application.api.LatestPlay
import mittag.core.application.api.PlayerSeat
import mittag.core.application.api.PlaySeat
import mittag.core.application.api.PlayListItem
import mittag.core.domain.PlayDetails
import java.time.Instant

/**
 * Wire body of `GET /api/circles/{slug}/plays/latest`: the Circle's latest Play of one Game Type, its seats in seat
 * order. Answered as 204 with no body when the Circle has no Play of that type.
 */
data class LatestPlayDto(
    val playId: String,
    val startedAt: Instant,
    val lastActivityAt: Instant,
    val participants: List<PlaySeatDto>,
)

/**
 * One Play of the Circle's recent or running list: its game type key, start, last activity, seats and the Game Type's
 * [details] object, serialized as the Game Type wrote it (null when no Game Type contributes any).
 */
data class PlayListItemDto(
    val playId: String,
    val gameType: String,
    val startedAt: Instant,
    val lastActivityAt: Instant,
    val participants: List<PlaySeatDto>,
    val details: PlayDetails?,
)

/** One seat: [playerId] and [name] for a Player, [guestName] for a Guest; the other members are null. */
data class PlaySeatDto(
    val seat: Int,
    val playerId: String?,
    val name: String?,
    val guestName: String?,
)

internal fun LatestPlay.toDto() = LatestPlayDto(
    playId = playId.value,
    startedAt = startedAt,
    lastActivityAt = lastActivityAt,
    participants = participants.map { it.toDto() },
)

internal fun PlayListItem.toDto() = PlayListItemDto(
    playId = playId.value,
    gameType = gameType,
    startedAt = startedAt,
    lastActivityAt = lastActivityAt,
    participants = participants.map { it.toDto() },
    details = details,
)

/** The wire shape is flat: a Player seat fills [PlaySeatDto.playerId] and name, a Guest seat its guest name. */
internal fun PlaySeat.toDto(): PlaySeatDto = when (this) {
    is PlayerSeat -> PlaySeatDto(seat = seat, playerId = playerId.value, name = name, guestName = null)
    is GuestSeat -> PlaySeatDto(seat = seat, playerId = null, name = null, guestName = guestName)
}
