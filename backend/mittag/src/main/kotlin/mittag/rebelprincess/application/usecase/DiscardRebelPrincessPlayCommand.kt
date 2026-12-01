package mittag.rebelprincess.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.rebelprincess.application.api.DiscardRebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Discards a running Rebel Princess Play, through the Play's store under its row lock: a Play with no Round is deleted, its
 * Rebel Princess part first and then the Play, so nothing is left behind, and the answer is
 * [DiscardRebelPrincessPlay.Result.Discarded]. A Play with Rounds is abandoned and its finish stamped now, with its last
 * activity unchanged. The change is saved in one transaction.
 */
@Transactional
class DiscardRebelPrincessPlayCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    plays: PlayRepository,
    rebelPrincessPlays: RebelPrincessPlayRepository,
    private val clock: Clock,
) : DiscardRebelPrincessPlay {

    private val store = RebelPrincessPlayStore(plays, rebelPrincessPlays, players)

    override fun discard(actor: Actor, slug: String, playId: PlayId): DiscardRebelPrincessPlay.Result {
        val circle = policy.circleFor(circles, actor, slug)
        val progress = store.changeOrDelete(circle, playId) { play, rebelPrincessPlay ->
            rebelPrincessPlay.requireRunning()
            if (rebelPrincessPlay.rounds.isEmpty()) {
                null
            } else {
                play.copy(finishedAt = clock.storedNow()) to rebelPrincessPlay.abandon()
            }
        }
        return progress?.let { DiscardRebelPrincessPlay.Result.Abandoned(it) } ?: DiscardRebelPrincessPlay.Result.Discarded
    }
}
