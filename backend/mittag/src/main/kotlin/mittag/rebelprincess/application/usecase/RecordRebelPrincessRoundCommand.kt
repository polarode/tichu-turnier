package mittag.rebelprincess.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.application.api.RecordRebelPrincessRound
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import mittag.rebelprincess.domain.RecordedRound
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Records one Round into a running Rebel Princess Play: checks the Circle and the actor's access, then, under the Play's row
 * lock, that the Play is running, then the seats (see [resolveRoundSeats]): the count, one holder each, the line-up against the
 * Play's participants (a newcomer takes the next seat), and the Round Card's rules. The Round is numbered after the Rounds
 * before it and stamped now; the Play's last activity moves to now and its new participants are saved. The Play and its Round
 * are saved in one transaction.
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

        val circlePlayers = players.findByCircle(circle.id).associateBy { it.id.value }
        val resolved = resolveRoundSeats(command.card, command.seats, play, circlePlayers)

        val now = clock.storedNow()
        val round = RecordedRound(
            number = rebelPrincessPlay.rounds.size + 1,
            card = command.card,
            recordedAt = now,
            seats = resolved.seats,
        )
        val updatedPlay = play.copy(lastActivityAt = now, participants = resolved.everyParticipant)
        plays.save(updatedPlay)
        val updatedRebelPrincessPlay = rebelPrincessPlays.save(rebelPrincessPlay.copy(rounds = rebelPrincessPlay.rounds + round))
        return rebelPrincessProgress(updatedPlay, updatedRebelPrincessPlay, players)
    }
}
