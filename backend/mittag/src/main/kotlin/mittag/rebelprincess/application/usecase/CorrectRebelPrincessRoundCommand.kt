package mittag.rebelprincess.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.rebelprincess.application.api.CorrectRebelPrincessRound
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Corrects one Round of a running Rebel Princess Play: checks the Circle and the actor's access, then, under the Play's row
 * lock, that the Play is running and has a Round with the number given, then the new seats (see [resolveRoundSeats]). The
 * Round takes the new card and seats and keeps its number and its recording time; the Play's last activity moves to now and
 * its new participants are saved. The Play and its Round are saved in one transaction.
 */
@Transactional
class CorrectRebelPrincessRoundCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val rebelPrincessPlays: RebelPrincessPlayRepository,
    private val clock: Clock,
) : CorrectRebelPrincessRound {

    override fun correct(command: CorrectRebelPrincessRound.Command): RebelPrincessPlayProgress {
        val circle = policy.circleFor(circles, command.actor, command.slug)
        val (play, rebelPrincessPlay) = findRebelPrincessPlay(plays, rebelPrincessPlays, circle, command.playId, forUpdate = true)
        rebelPrincessPlay.requireRunning()
        val stored = rebelPrincessPlay.roundOrNotFound(command.number)

        val circlePlayers = players.findByCircle(circle.id).associateBy { it.id.value }
        val resolved = resolveRoundSeats(command.card, command.seats, play, circlePlayers)

        val now = clock.storedNow()
        val corrected = stored.copy(card = command.card, seats = resolved.seats)
        val updatedPlay = play.copy(lastActivityAt = now, participants = resolved.everyParticipant)
        plays.save(updatedPlay)
        val updatedRebelPrincessPlay = rebelPrincessPlays.save(rebelPrincessPlay.withRoundReplaced(corrected))
        return rebelPrincessProgress(updatedPlay, updatedRebelPrincessPlay, players)
    }
}
