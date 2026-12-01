package mittag.rebelprincess.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.Account
import mittag.core.domain.AccountRole
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.core.vocabulary.ForbiddenException
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.application.api.ReopenRebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Returns a finished or abandoned Rebel Princess Play to running, Owner-only: checks the Circle and the actor's access first,
 * then that the actor is an Owner Account (any other actor gets FORBIDDEN), then, under the Play's row lock, the reopen rules
 * of the domain. The Play's finish is cleared and its last activity does not move; its Rounds are kept. The change is saved in
 * one transaction.
 */
@Transactional
class ReopenRebelPrincessPlayCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val rebelPrincessPlays: RebelPrincessPlayRepository,
) : ReopenRebelPrincessPlay {

    override fun reopen(actor: Actor, slug: String, playId: PlayId): RebelPrincessPlayProgress {
        val circle = policy.circleFor(circles, actor, slug)
        if (actor !is Account || actor.role != AccountRole.OWNER) {
            throw ForbiddenException("Only the Owner may reopen a Rebel Princess Play")
        }
        val (play, rebelPrincessPlay) = findRebelPrincessPlay(plays, rebelPrincessPlays, circle, playId, forUpdate = true)
        val reopened = rebelPrincessPlay.reopen()

        val updatedPlay = play.copy(finishedAt = null)
        plays.save(updatedPlay)
        val saved = rebelPrincessPlays.save(reopened)
        return rebelPrincessProgress(updatedPlay, saved, players)
    }
}
