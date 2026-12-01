package mittag.core.domain

/** Who sat in a seat of a Play's Round or Game, mirroring [PlayParticipant]: a Player of the Circle or a Guest. */
sealed interface SeatOccupant

/** A seat held by a Player of the Circle. */
data class PlayerOccupant(val playerId: PlayerId) : SeatOccupant

/** A seat held by a Guest, under its normalized name, for the Play the Round or Game belongs to. */
data class GuestOccupant(val guestName: String) : SeatOccupant
