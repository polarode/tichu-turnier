package mittag.rebelprincess.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.application.usecase.requireOneHolderEach
import mittag.core.application.usecase.resolveLineUp
import mittag.core.domain.CircleRepository
import mittag.core.domain.GuestOccupant
import mittag.core.domain.GuestParticipant
import mittag.core.domain.PlayParticipant
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerOccupant
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.PlayerRepository
import mittag.core.domain.SeatOccupant
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.application.api.RecordRebelPrincessRound
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import mittag.rebelprincess.domain.RebelPrincessRule
import mittag.rebelprincess.domain.RebelPrincessRuleViolation
import mittag.rebelprincess.domain.RecordedRound
import mittag.rebelprincess.domain.RoundSeat
import mittag.rebelprincess.domain.checkRound
import mittag.rebelprincess.vocabulary.GameInvalidException
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Records one Round into a running Rebel Princess Play: checks the Circle and the actor's access, then, under the Play's row
 * lock, that the Play is running, then the seats: their count, one holder each, and the line-up against the Play's
 * participants (a newcomer takes the next seat). The Round is checked against its Round Card, and a broken rule is refused
 * with the field it names. The Round is numbered after the Rounds before it and stamped now; the Play's last activity moves
 * to now and its new participants are saved. The Play and its Round are saved in one transaction.
 */
@Transactional
class RecordRebelPrincessRoundCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val rebelPrincessPlays: RebelPrincessPlayRepository,
    private val clock: Clock,
) : RecordRebelPrincessRound {

    override fun record(command: RecordRebelPrincessRound.Command): RebelPrincessPlayProgress {
        val circle = policy.circleFor(circles, command.actor, command.slug)
        val (play, rebelPrincessPlay) = findRebelPrincessPlay(plays, rebelPrincessPlays, circle, command.playId, forUpdate = true)
        rebelPrincessPlay.requireRunning()
        requireSeatCount(command.seats.size)
        val holders = command.seats.map { it.holder }
        requireOneHolderEach(holders, field = "seats")

        val circlePlayers = players.findByCircle(circle.id).associateBy { it.id.value }
        val lineUp = resolveLineUp(holders, circlePlayers, play.participants)
        val everyParticipant = play.participants + lineUp.joined
        val seats = command.seats.zip(lineUp.occupants) { seat, occupant ->
            RoundSeat(
                playSeat = occupant.playSeatIn(everyParticipant),
                proposals = seat.proposals,
                princess = seat.princess,
            )
        }
        checkRoundOrRefuse(command, seats)

        val now = clock.storedNow()
        val round = RecordedRound(
            number = rebelPrincessPlay.rounds.size + 1,
            card = command.card,
            recordedAt = now,
            seats = seats,
        )
        val updatedPlay = play.copy(lastActivityAt = now, participants = everyParticipant)
        plays.save(updatedPlay)
        val updatedRebelPrincessPlay = rebelPrincessPlays.save(rebelPrincessPlay.copy(rounds = rebelPrincessPlay.rounds + round))
        return rebelPrincessProgress(updatedPlay, updatedRebelPrincessPlay, players)
    }

    /** Runs the Round Card's rules; a broken one is refused on `seats` for the player count, else on `proposals`. */
    private fun checkRoundOrRefuse(command: RecordRebelPrincessRound.Command, seats: List<RoundSeat>) {
        try {
            checkRound(command.card, seats.map { it.proposals })
        } catch (violation: RebelPrincessRuleViolation) {
            val field = if (violation.reason == RebelPrincessRule.PLAYER_COUNT) "seats" else "proposals"
            throw GameInvalidException(field, violation.message ?: "The Round breaks a Round Card rule")
        }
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
