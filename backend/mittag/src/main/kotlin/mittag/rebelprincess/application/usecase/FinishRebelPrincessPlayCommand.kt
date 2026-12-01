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
 * Finishes a running Rebel Princess Play with at least one Round: checks the Circle and the actor's access, then, under the
 * Play's row lock, the finish rules of the domain. The Play's finish is stamped now; its last activity does not move. The
 * Play and its record are saved in one transaction.
 */
@Transactional
class FinishRebelPrincessPlayCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val rebelPrincessPlays: RebelPrincessPlayRepository,
    private val clock: Clock,
) : FinishRebelPrincessPlay {

    override fun finish(actor: Actor, slug: String, playId: PlayId): RebelPrincessPlayProgress {
        val circle = policy.circleFor(circles, actor, slug)
        val (play, rebelPrincessPlay) = findRebelPrincessPlay(plays, rebelPrincessPlays, circle, playId, forUpdate = true)
        val finished = rebelPrincessPlay.finish()

        val updatedPlay = play.copy(finishedAt = clock.storedNow())
        plays.save(updatedPlay)
        val saved = rebelPrincessPlays.save(finished)
        return rebelPrincessProgress(updatedPlay, saved, players)
    }
}
