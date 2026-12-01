package mittag.tichu.application.api

/**
 * Who holds a seat as the caller names it: a Player of the Circle by [playerId], or a Guest by [guestName]. Exactly one
 * of the two is set; [holdsExactlyOne] tells whether it is. Shared by a Standalone Game's seats, a Match's game seats
 * and a Match's four seats.
 */
data class SeatHolder(
    val playerId: String?,
    val guestName: String?,
) {

    /** Whether exactly one of [playerId] and [guestName] is set: a seat holds one Player or one Guest, never both or none. */
    val holdsExactlyOne: Boolean
        get() = (playerId == null) != (guestName == null)
}
