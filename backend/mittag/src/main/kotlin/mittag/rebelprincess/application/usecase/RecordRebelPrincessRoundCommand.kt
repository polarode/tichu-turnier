package mittag.rebelprincess.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.application.api.RecordRebelPrincessRound
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Records one Round into a running Rebel Princess Play: checks the Circle and the actor's access, then, through the Play's
 * store under its row lock, that the Play is running, then the seats (see [resolveRoundSeats]): the count, one holder each, the
 * line-up against the Play's participants (a newcomer takes the next seat), and the Round Card's rules. The Round is numbered
 * after the Rounds before it and stamped now, with the Beschiss mark the table gave it; the Play's last activity moves to now
 * and its new participants are saved. The Play and its Round are saved in one transaction.
 */
@Transactional
class RecordRebelPrincessRoundCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    plays: PlayRepository,
    rebelPrincessPlays: RebelPrincessPlayRepository,
    private val clock: Clock,
) : RecordRebelPrincessRound {

    private val store = RebelPrincessPlayStore(plays, rebelPrincessPlays, players)

    override fun record(command: RecordRebelPrincessRound.Command): RebelPrincessPlayProgress {
        val circle = policy.circleFor(circles, command.actor, command.slug)
        return store.change(circle, command.playId) { play, rebelPrincessPlay ->
            rebelPrincessPlay.requireRunning()
            val circlePlayers = players.findByCircle(circle.id).associateBy { it.id.value }
            val resolved = resolveRoundSeats(command.card, command.seats, play, circlePlayers)
            val now = clock.storedNow()
            play.copy(lastActivityAt = now, participants = resolved.everyParticipant) to
                rebelPrincessPlay.withRoundAdded(
                    card = command.card,
                    seats = resolved.seats,
                    beschiss = command.beschiss,
                    recordedAt = now,
                )
        }
    }
}
