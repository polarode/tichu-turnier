package mittag.tichu.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.tichu.application.api.AbandonTichuMatch
import mittag.tichu.application.api.TichuMatchProgress
import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.TichuMatchRepository
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Ends a running Tichu Match as Abandoned: checks the Circle and the actor's access, then, under the Match's row lock,
 * that the Play is a Match of that Circle and [mittag.tichu.domain.TichuMatch.abandon] (which needs a running Match). The
 * Play is finished now; its last activity does not move. The Play and the Match are saved in one transaction.
 */
@Transactional
class AbandonTichuMatchCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val matches: TichuMatchRepository,
    private val games: TichuGameRepository,
    private val clock: Clock,
) : AbandonTichuMatch {

    private val store = TichuMatchStore(plays, matches, games, players)

    override fun abandon(actor: Actor, slug: String, playId: PlayId): TichuMatchProgress {
        val circle = policy.circleFor(circles, actor, slug)
        return store.change(circle, playId) { play, match, _ ->
            play.copy(finishedAt = clock.storedNow()) to match.abandon()
        }
    }
}
