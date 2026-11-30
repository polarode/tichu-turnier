package mittag.core.application.api

import mittag.core.domain.PlayerId

/**
 * One seat of a Play as the Circle sees it, in seat order (glossary: Play). A Player seat carries that Player's current
 * name; a Guest seat carries the guest name. The seat's Player row always exists: play_participants.player_id is
 * ON DELETE RESTRICT, so a seated Player that cannot be read is an invariant breach, and the use case fails rather than
 * answering a null name.
 */
sealed interface PlaySeat {
    val seat: Int
}

/** A seat held by a Player of the Circle, under the Player's current [name]. */
data class PlayerSeat(
    override val seat: Int,
    val playerId: PlayerId,
    val name: String,
) : PlaySeat

/** A seat held by a Guest, under its normalized [guestName]. */
data class GuestSeat(
    override val seat: Int,
    val guestName: String,
) : PlaySeat
