package mittag.rebelprincess.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.rebelprincess.application.api.DeleteRebelPrincessRound
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Deletes one Round of a running Rebel Princess Play: checks the Circle and the actor's access, then, through the Play's store
 * under its row lock, that the Play is running and has a Round with the number given. The Rounds after it move down one number,
 * so the numbers stay 1 to n. The Play's participants stay as they are, as seats are append-only; its last activity moves to
 * now. The Play and its Rounds are saved in one transaction.
 */
@Transactional
class DeleteRebelPrincessRoundCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    plays: PlayRepository,
    rebelPrincessPlays: RebelPrincessPlayRepository,
    private val clock: Clock,
) : DeleteRebelPrincessRound {

    private val store = RebelPrincessPlayStore(plays, rebelPrincessPlays, players)

    override fun delete(actor: Actor, slug: String, playId: PlayId, number: Int): RebelPrincessPlayProgress {
        val circle = policy.circleFor(circles, actor, slug)
        return store.change(circle, playId) { play, rebelPrincessPlay ->
            rebelPrincessPlay.requireRunning()
            rebelPrincessPlay.roundOrNotFound(number)
            play.copy(lastActivityAt = clock.storedNow()) to rebelPrincessPlay.withoutRound(number)
        }
    }
}
