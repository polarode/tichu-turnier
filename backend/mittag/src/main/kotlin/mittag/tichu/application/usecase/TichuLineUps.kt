package mittag.tichu.application.usecase

import mittag.core.application.api.SeatHolder
import mittag.core.application.usecase.requireOneHolderEach
import mittag.core.domain.GuestOccupant
import mittag.core.domain.GuestParticipant
import mittag.core.domain.PlayParticipant
import mittag.core.domain.PlayerOccupant
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.SeatOccupant
import mittag.core.vocabulary.InvalidFieldException
import mittag.tichu.application.api.RecordTichuGame

/*
 * The line-up of a Tichu Game or Match: who sits in each seat. Shared by the Standalone Game, the Match's Games and the
 * four seats of a new Match, so the Tichu seat rules live here once. The game-neutral rules are in mittag.core.
 */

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

/** The seats of [teams] in seat order, as the line-up rules see them. */
internal fun seatHoldersOf(teams: List<RecordTichuGame.Team>): List<SeatHolder> =
    teams.flatMap { it.seats }.map { it.holder }
