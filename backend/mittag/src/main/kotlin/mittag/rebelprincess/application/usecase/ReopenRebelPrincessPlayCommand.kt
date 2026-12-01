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

/**
 * Returns a finished or abandoned Rebel Princess Play to running, Owner-only: checks the Circle and the actor's access first,
 * then that the actor is an Owner Account (any other actor gets FORBIDDEN), then, through the Play's store under its row lock,
 * the reopen rules of the domain. The Play's finish is cleared and its last activity does not move; its Rounds are kept. The
 * change is saved in one transaction.
 */
@Transactional
class ReopenRebelPrincessPlayCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    plays: PlayRepository,
    rebelPrincessPlays: RebelPrincessPlayRepository,
) : ReopenRebelPrincessPlay {

    private val store = RebelPrincessPlayStore(plays, rebelPrincessPlays, players)

    override fun reopen(actor: Actor, slug: String, playId: PlayId): RebelPrincessPlayProgress {
        val circle = policy.circleFor(circles, actor, slug)
        if (actor !is Account || actor.role != AccountRole.OWNER) {
            throw ForbiddenException("Only the Owner may reopen a Rebel Princess Play")
        }
        return store.change(circle, playId) { play, rebelPrincessPlay ->
            play.copy(finishedAt = null) to rebelPrincessPlay.reopen()
        }
    }
}
