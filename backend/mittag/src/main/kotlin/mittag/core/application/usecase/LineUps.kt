package mittag.core.application.usecase

import mittag.core.application.api.SeatHolder
import mittag.core.domain.GuestOccupant
import mittag.core.domain.GuestParticipant
import mittag.core.domain.PlayParticipant
import mittag.core.domain.Player
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayerOccupant
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.SeatOccupant
import mittag.core.domain.normalizePlayerName
import mittag.core.domain.playerNameKey
import mittag.core.vocabulary.InvalidFieldException
import mittag.core.vocabulary.InvalidLineUpException

/*
 * The line-up of one deal or Round of a Play: who sits in each seat. Shared by every Game Type, so the seat rules live
 * here once.
 */

/**
 * The outcome of checking the line-up of one deal or Round of a Play: who sits in each seat, in seat order ([occupants]),
 * and the participants the Play gains ([joined]), that is the Players and Guests it did not have yet, at the next seats.
 */
internal class LineUp(val occupants: List<SeatOccupant>, val joined: List<PlayParticipant>)

/** Each seat names exactly one Player or one Guest, else an [InvalidFieldException] on [field]. */
internal fun requireOneHolderEach(holders: List<SeatHolder>, field: String) {
    if (holders.any { !it.holdsExactlyOne }) {
        throw InvalidFieldException(field, "Each seat holds exactly one Player or one Guest")
    }
}

/**
 * Checks the seats of one deal or Round, in seat order, against the Circle's Players and the Play's [participants] (none for a
 * new Play), and resolves each to its occupant. A Player sits once and belongs to the Circle. A Guest's name is
 * normalized, not blank or over-long, not shared with another Guest of the deal, and not named like a Player of the
 * Circle; a Guest already in the Play, under the same normalized name, is that Guest and does not join again.
 */
internal fun resolveLineUp(
    seats: List<SeatHolder>,
    circlePlayers: Map<String, Player>,
    participants: List<PlayParticipant>,
): LineUp {
    val seated = mutableSetOf<String>()
    val guestKeys = mutableSetOf<String>()
    val playerKeys = circlePlayers.values.map { playerNameKey(it.name) }.toSet()
    val knownPlayers = participants.filterIsInstance<PlayerParticipant>().map { it.playerId.value }.toSet()
    val knownGuests = participants.filterIsInstance<GuestParticipant>().associateBy { playerNameKey(it.guestName) }
    val occupants = mutableListOf<SeatOccupant>()
    val joined = mutableListOf<PlayParticipant>()
    fun nextSeat(): Int = participants.size + joined.size
    for (seat in seats) {
        val playerId = seat.playerId
        if (playerId != null) {
            if (playerId !in circlePlayers) {
                throw InvalidLineUpException("Player '$playerId' is not in this Circle")
            }
            if (!seated.add(playerId)) {
                throw InvalidLineUpException("A Player may sit in only one seat")
            }
            if (playerId !in knownPlayers) {
                joined += PlayerParticipant(nextSeat(), PlayerId(playerId))
            }
            occupants += PlayerOccupant(PlayerId(playerId))
        } else {
            val name = normalizePlayerName(requireNotNull(seat.guestName))
            if (name.isEmpty()) {
                throw InvalidLineUpException("Guest name must not be blank")
            }
            if (name.length > PlayerNameValidator.MAX_LENGTH) {
                throw InvalidLineUpException("Guest name must be at most ${PlayerNameValidator.MAX_LENGTH} characters")
            }
            val key = playerNameKey(name)
            if (!guestKeys.add(key)) {
                throw InvalidLineUpException("Two Guests may not share the name '$name'")
            }
            if (key in playerKeys) {
                throw InvalidLineUpException("A Guest may not be named like a Player of this Circle")
            }
            val known = knownGuests[key]
            if (known != null) {
                occupants += GuestOccupant(known.guestName)
            } else {
                joined += GuestParticipant(nextSeat(), name)
                occupants += GuestOccupant(name)
            }
        }
    }
    return LineUp(occupants, joined)
}
