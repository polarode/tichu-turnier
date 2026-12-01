package mittag.rebelprincess.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.rebelprincess.application.api.FinishRebelPrincessPlay
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Finishes a running Rebel Princess Play with at least one Round: checks the Circle and the actor's access, then, through the
 * Play's store under its row lock, the finish rules of the domain. The Play's finish is stamped now; its last activity does not
 * move. The Play and its Rebel Princess part are saved in one transaction.
 */
@Transactional
class FinishRebelPrincessPlayCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    plays: PlayRepository,
    rebelPrincessPlays: RebelPrincessPlayRepository,
    private val clock: Clock,
) : FinishRebelPrincessPlay {

    private val store = RebelPrincessPlayStore(plays, rebelPrincessPlays, players)

    override fun finish(actor: Actor, slug: String, playId: PlayId): RebelPrincessPlayProgress {
        val circle = policy.circleFor(circles, actor, slug)
        return store.change(circle, playId) { play, rebelPrincessPlay ->
            play.copy(finishedAt = clock.storedNow()) to rebelPrincessPlay.finish()
        }
    }
}
