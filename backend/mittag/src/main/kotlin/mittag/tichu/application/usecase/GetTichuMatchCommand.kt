package mittag.tichu.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.tichu.application.api.GetTichuMatch
import mittag.tichu.application.api.TichuMatchProgress
import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.TichuMatchRepository

/**
 * The progress of a Tichu Match: its Play and Match read for the actor's Circle, with its Games in number order and the
 * totals, tie flag and names built as [matchProgress] builds them.
 */
class GetTichuMatchCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val matches: TichuMatchRepository,
    private val games: TichuGameRepository,
) : GetTichuMatch {

    override fun progress(actor: Actor, slug: String, playId: PlayId): TichuMatchProgress {
        val circle = policy.circleFor(circles, actor, slug)
        val (play, match) = findMatch(plays, matches, circle, playId)
        return matchProgress(play, match, games.findByPlayIds(listOf(play.id)), players)
    }
}
