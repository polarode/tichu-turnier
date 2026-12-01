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
 * Discards a running Rebel Princess Play: checks the Circle and the actor's access, then, under the Play's row lock, that it
 * is running. A Play with no Round is deleted, its record first and then the Play, so nothing is left behind; the answer is
 * [DiscardRebelPrincessPlay.Result.Discarded]. A Play with Rounds is abandoned and its finish stamped now, with its last
 * activity unchanged. The change is saved in one transaction.
 */
@Transactional
class DiscardRebelPrincessPlayCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val rebelPrincessPlays: RebelPrincessPlayRepository,
    private val clock: Clock,
) : DiscardRebelPrincessPlay {

    override fun discard(actor: Actor, slug: String, playId: PlayId): DiscardRebelPrincessPlay.Result {
        val circle = policy.circleFor(circles, actor, slug)
        val (play, rebelPrincessPlay) = findRebelPrincessPlay(plays, rebelPrincessPlays, circle, playId, forUpdate = true)
        rebelPrincessPlay.requireRunning()
        if (rebelPrincessPlay.rounds.isEmpty()) {
            rebelPrincessPlays.delete(playId)
            plays.delete(playId)
            return DiscardRebelPrincessPlay.Result.Discarded
        }

        val updatedPlay = play.copy(finishedAt = clock.storedNow())
        plays.save(updatedPlay)
        val saved = rebelPrincessPlays.save(rebelPrincessPlay.abandon())
        return DiscardRebelPrincessPlay.Result.Abandoned(rebelPrincessProgress(updatedPlay, saved, players))
    }
}
