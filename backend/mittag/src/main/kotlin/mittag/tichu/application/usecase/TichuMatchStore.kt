package mittag.tichu.application.usecase

import mittag.core.domain.Circle
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.tichu.application.api.TichuMatchProgress
import mittag.tichu.domain.MatchTotals
import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.TichuMatch
import mittag.tichu.domain.TichuMatchRepository
import mittag.tichu.domain.matchTotals

/**
 * The Match commands that change a Match without adding a Game (abandon, draw, reopen) share this path. [change] gets the
 * Match's Play, the Match and its totals, read under the Match's row lock, and returns the Play and the Match to save; it
 * may throw a refused state before anything is saved. The Play and the Match are saved in one transaction, the caller's,
 * and their progress is answered.
 */
internal class TichuMatchStore(
    private val plays: PlayRepository,
    private val matches: TichuMatchRepository,
    private val games: TichuGameRepository,
    private val players: PlayerRepository,
) {

    /** Changes the Match of [playId] in [circle] as [change] decides, and answers its progress. */
    fun change(circle: Circle, playId: PlayId, change: MatchChange): TichuMatchProgress {
        val (play, match) = findMatch(plays, matches, circle, playId, forUpdate = true)
        val matchGames = games.findByPlayIds(listOf(play.id))
        val scores = scoreGames(matchGames)
        val (updatedPlay, updatedMatch) = change(play, match, matchTotals(scores))
        plays.save(updatedPlay)
        matches.save(updatedMatch)
        return matchProgress(updatedPlay, updatedMatch, matchGames, players, scores)
    }
}

/** A change of a Match: from its Play, the Match and its totals, the Play and the Match to save. */
internal typealias MatchChange = (play: Play, match: TichuMatch, totals: MatchTotals) -> Pair<Play, TichuMatch>
