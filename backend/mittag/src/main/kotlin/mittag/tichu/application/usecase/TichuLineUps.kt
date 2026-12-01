package mittag.tichu.application.usecase

import mittag.core.application.usecase.PlayerNameValidator
import mittag.core.domain.GuestParticipant
import mittag.core.domain.PlayParticipant
import mittag.core.domain.Player
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.normalizePlayerName
import mittag.core.domain.playerNameKey
import mittag.core.vocabulary.InvalidFieldException
import mittag.core.vocabulary.InvalidLineUpException
import mittag.tichu.application.api.RecordTichuGame
import mittag.tichu.application.api.SeatHolder
import mittag.tichu.domain.GuestOccupant
import mittag.tichu.domain.PlayerOccupant
import mittag.tichu.domain.SeatOccupant

/*
 * The line-up of a Tichu Game or Match: who sits in each seat. Shared by the Standalone Game, the Match's Games and the
 * four seats of a new Match, so the seat rules live here once.
 */

/**
 * The outcome of checking one Game's line-up: who sits in each seat, in seat order ([occupants]), and the participants
 * the Play gains ([joined]), that is the Players and Guests it did not have yet, at the next seats.
 */
internal class LineUp(val occupants: List<SeatOccupant>, val joined: List<PlayParticipant>)

/**
 * The participants of a Play's seats 0 to 3 as Game 1 of a Match seats them: seat i holds the occupant at index i, in seat
 * order, so the seats are exactly that Game's line-up and nobody else.
 */
internal fun firstGameSeats(occupants: List<SeatOccupant>): List<PlayParticipant> = occupants.mapIndexed { seat, occupant ->
    when (occupant) {
        is PlayerOccupant -> PlayerParticipant(seat, occupant.playerId)
        is GuestOccupant -> GuestParticipant(seat, occupant.guestName)
    }
}

/** Two teams of two seats, each seat naming exactly one Player or one Guest. */
internal fun requireTeams(teams: List<RecordTichuGame.Team>) {
    if (teams.size != 2 || teams.any { it.seats.size != 2 }) {
        throw InvalidFieldException(
            "teams",
            "A Tichu Game needs exactly 2 teams of 2 seats, got ${teams.size} teams",
        )
    }
    requireOneHolderEach(seatHoldersOf(teams), field = "teams")
}

/** Each seat names exactly one Player or one Guest, else an [InvalidFieldException] on [field]. */
internal fun requireOneHolderEach(holders: List<SeatHolder>, field: String) {
    if (holders.any { !it.holdsExactlyOne }) {
        throw InvalidFieldException(field, "Each seat holds exactly one Player or one Guest")
    }
}

/** The seats of [teams] in seat order, as the line-up rules see them. */
internal fun seatHoldersOf(teams: List<RecordTichuGame.Team>): List<SeatHolder> =
    teams.flatMap { it.seats }.map { it.holder }

/**
 * Checks the seats of one Game, in seat order, against the Circle's Players and the Play's [participants] (none for a
 * new Play), and resolves each to its occupant. A Player sits once and belongs to the Circle. A Guest's name is
 * normalized, not blank or over-long, not shared with another Guest of the Game, and not named like a Player of the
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
