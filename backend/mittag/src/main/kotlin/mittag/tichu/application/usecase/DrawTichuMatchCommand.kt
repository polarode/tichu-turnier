package mittag.tichu.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.tichu.application.api.DrawTichuMatch
import mittag.tichu.application.api.TichuMatchProgress
import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.TichuMatchRepository
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Ends a running Tichu Match as a Draw: checks the Circle and the actor's access, then, under the Match's row lock, that
 * the Play is a Match of that Circle, then [mittag.tichu.domain.TichuMatch.draw] over the Match's totals (which needs a
 * tie at or past the Target). The Play is finished now; its last activity does not move. The Play and the Match are saved
 * in one transaction.
 */
@Transactional
class DrawTichuMatchCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val matches: TichuMatchRepository,
    private val games: TichuGameRepository,
    private val clock: Clock,
) : DrawTichuMatch {

    private val store = TichuMatchStore(plays, matches, games, players)

    override fun draw(actor: Actor, slug: String, playId: PlayId): TichuMatchProgress {
        val circle = policy.circleFor(circles, actor, slug)
        return store.change(circle, playId) { play, match, totals ->
            play.copy(finishedAt = clock.storedNow()) to match.draw(totals)
        }
    }
}
