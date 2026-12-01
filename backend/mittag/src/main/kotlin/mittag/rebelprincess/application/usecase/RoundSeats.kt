package mittag.rebelprincess.application.usecase

import mittag.core.application.usecase.requireOneHolderEach
import mittag.core.application.usecase.resolveLineUp
import mittag.core.domain.GuestOccupant
import mittag.core.domain.GuestParticipant
import mittag.core.domain.Play
import mittag.core.domain.PlayParticipant
import mittag.core.domain.Player
import mittag.core.domain.PlayerOccupant
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.SeatOccupant
import mittag.core.vocabulary.InvalidFieldException
import mittag.core.vocabulary.NotFoundException
import mittag.rebelprincess.application.api.RecordRebelPrincessRound
import mittag.rebelprincess.domain.RebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessRule
import mittag.rebelprincess.domain.RebelPrincessRuleViolation
import mittag.rebelprincess.domain.RecordedRound
import mittag.rebelprincess.domain.RoundCard
import mittag.rebelprincess.domain.RoundSeat
import mittag.rebelprincess.domain.checkRound
import mittag.rebelprincess.vocabulary.GameInvalidException

/*
 * The write side of a Round, shared by recording, correcting and deleting one: the seat rules, the line-up against the Play's
 * participants, the Round Card's rules and the Round numbers.
 */

/** A Rebel Princess Play has three to six seats, one holder each. */
internal fun requireSeatCount(count: Int) {
    if (count !in 3..6) {
        throw InvalidFieldException("seats", "A Rebel Princess Play needs 3 to 6 seats, got $count")
    }
}

/** The Round numbered [number] of this Play, or not found when the Play has no Round with that number. */
internal fun RebelPrincessPlay.roundOrNotFound(number: Int): RecordedRound =
    roundNumbered(number) ?: throw NotFoundException("No Round $number in Rebel Princess Play '${playId.value}'")

/** The seats of one Round as the Play records them, and every participant of the Play once the Round's newcomers have joined. */
internal class ResolvedRoundSeats(val seats: List<RoundSeat>, val everyParticipant: List<PlayParticipant>)

/**
 * Checks the seats of a Round of [play] for [card]: their count (3 to 6), one holder each, the line-up against the Play's
 * participants (a newcomer takes the next seat), then the Round Card's rules. Each seat becomes a [RoundSeat] under its Play seat.
 */
internal fun resolveRoundSeats(
    card: RoundCard,
    seats: List<RecordRebelPrincessRound.Seat>,
    play: Play,
    circlePlayers: Map<String, Player>,
): ResolvedRoundSeats {
    requireSeatCount(seats.size)
    val holders = seats.map { it.holder }
    requireOneHolderEach(holders, field = "seats")

    val lineUp = resolveLineUp(holders, circlePlayers, play.participants)
    val everyParticipant = play.participants + lineUp.joined
    val roundSeats = seats.zip(lineUp.occupants) { seat, occupant ->
        RoundSeat(
            playSeat = occupant.playSeatIn(everyParticipant),
            proposals = seat.proposals,
            princess = seat.princess,
        )
    }
    checkRoundOrRefuse(card, roundSeats)
    return ResolvedRoundSeats(roundSeats, everyParticipant)
}

/** Runs the Round Card's rules; a broken one is refused on `seats` for the player count, else on `proposals`. */
private fun checkRoundOrRefuse(card: RoundCard, seats: List<RoundSeat>) {
    try {
        checkRound(card, seats.map { it.proposals })
    } catch (violation: RebelPrincessRuleViolation) {
        val field = if (violation.reason == RebelPrincessRule.PLAYER_COUNT) "seats" else "proposals"
        throw GameInvalidException(field, violation.message ?: "The Round breaks a Round Card rule")
    }
}

/** The Play seat of this occupant among [participants]: the Player's seat, or the Guest's seat by its stored name. */
private fun SeatOccupant.playSeatIn(participants: List<PlayParticipant>): Int {
    val seat = when (this) {
        is PlayerOccupant -> participants.filterIsInstance<PlayerParticipant>().firstOrNull { it.playerId == playerId }
        is GuestOccupant -> participants.filterIsInstance<GuestParticipant>().firstOrNull { it.guestName == guestName }
    }
    return seat?.seat ?: error("Seat occupant $this is not a participant of its Play")
}
