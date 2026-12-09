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
 * Corrects one Round of a running Rebel Princess Play: checks the Circle and the actor's access, then, through the Play's store
 * under its row lock, that the Play is running and has a Round with the number given, then the new seats (see
 * [resolveRoundSeats]). The Round takes the new card, the new seats and the new Beschiss mark — or keeps the mark it carries
 * when the command names none — and keeps its number and its recording time; the Play's last activity moves to now and its new
 * participants are saved. The Play and its Round are saved in one transaction.
 */
@Transactional
class CorrectRebelPrincessRoundCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    plays: PlayRepository,
    rebelPrincessPlays: RebelPrincessPlayRepository,
    private val clock: Clock,
) : CorrectRebelPrincessRound {

    private val store = RebelPrincessPlayStore(plays, rebelPrincessPlays, players)

    override fun correct(command: CorrectRebelPrincessRound.Command): RebelPrincessPlayProgress {
        val circle = policy.circleFor(circles, command.actor, command.slug)
        return store.change(circle, command.playId) { play, rebelPrincessPlay ->
            rebelPrincessPlay.requireRunning()
            val stored = rebelPrincessPlay.roundOrNotFound(command.number)
            val circlePlayers = players.findByCircle(circle.id).associateBy { it.id.value }
            val resolved = resolveRoundSeats(command.card, command.seats, play, circlePlayers)
            val now = clock.storedNow()
            play.copy(lastActivityAt = now, participants = resolved.everyParticipant) to
                rebelPrincessPlay.withRoundReplaced(
                    stored.copy(
                        card = command.card,
                        beschiss = command.beschiss ?: stored.beschiss,
                        seats = resolved.seats,
                    ),
                )
        }
    }
}
