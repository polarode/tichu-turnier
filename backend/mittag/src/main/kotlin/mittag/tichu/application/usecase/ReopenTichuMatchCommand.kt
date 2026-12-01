package mittag.tichu.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.Account
import mittag.core.domain.AccountRole
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.core.vocabulary.ForbiddenException
import mittag.tichu.application.api.ReopenTichuMatch
import mittag.tichu.application.api.TichuMatchProgress
import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.TichuMatchRepository
import org.springframework.transaction.annotation.Transactional

/**
 * Returns a finished Tichu Match to running, Owner-only: checks the Circle and the actor's access first, then that the actor
 * is an Owner Account (a Shared Login or a Circle Admin that is not the Owner gets FORBIDDEN), then, under the Match's row
 * lock, the Play and the Match, then [mittag.tichu.domain.TichuMatch.reopen] (which needs a finished Match). The Match keeps
 * its Games; the Play is unfinished again and its last activity does not move. The Play and the Match are saved in one
 * transaction.
 */
@Transactional
class ReopenTichuMatchCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val matches: TichuMatchRepository,
    private val games: TichuGameRepository,
) : ReopenTichuMatch {

    private val store = TichuMatchStore(plays, matches, games, players)

    override fun reopen(actor: Actor, slug: String, playId: PlayId): TichuMatchProgress {
        val circle = policy.circleFor(circles, actor, slug)
        if (actor !is Account || actor.role != AccountRole.OWNER) {
            throw ForbiddenException("Only the Owner may reopen a Tichu Match")
        }
        return store.change(circle, playId) { play, match, _ ->
            play.copy(finishedAt = null) to match.reopen()
        }
    }
}
