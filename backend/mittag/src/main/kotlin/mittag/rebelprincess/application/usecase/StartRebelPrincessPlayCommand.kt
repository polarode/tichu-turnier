package mittag.rebelprincess.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.application.usecase.requireOneHolderEach
import mittag.core.application.usecase.resolveLineUp
import mittag.core.domain.CircleRepository
import mittag.core.domain.IdGenerator
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.application.api.StartRebelPrincessPlay
import mittag.rebelprincess.domain.REBEL_PRINCESS_GAME_TYPE
import mittag.rebelprincess.domain.RebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import mittag.rebelprincess.domain.RebelPrincessPlayStatus
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Starts a Rebel Princess Play: checks the Circle and the actor's access, then the seat count (3 to 6), then the first
 * line-up with the rules of a Standalone Game. The Play, starting and last active now, and the running Rebel Princess
 * record are saved in one transaction. The Play's participants are the seats, in seat order.
 */
@Transactional
class StartRebelPrincessPlayCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val rebelPrincessPlays: RebelPrincessPlayRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) : StartRebelPrincessPlay {

    override fun start(command: StartRebelPrincessPlay.Command): RebelPrincessPlayProgress {
        val circle = policy.circleFor(circles, command.actor, command.slug)
        requireSeatCount(command.seats.size)
        requireOneHolderEach(command.seats, field = "seats")

        val circlePlayers = players.findByCircle(circle.id).associateBy { it.id.value }
        val lineUp = resolveLineUp(command.seats, circlePlayers, participants = emptyList())

        val now = clock.storedNow()
        val play = plays.save(
            Play(
                id = PlayId(idGenerator.newId()),
                circleId = circle.id,
                gameType = REBEL_PRINCESS_GAME_TYPE,
                startedAt = now,
                lastActivityAt = now,
                finishedAt = null,
                participants = lineUp.joined,
            ),
        )
        val rebelPrincessPlay = rebelPrincessPlays.save(RebelPrincessPlay(play.id, RebelPrincessPlayStatus.RUNNING, rounds = emptyList()))
        return rebelPrincessProgress(play, rebelPrincessPlay, players)
    }

}
