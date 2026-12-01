package mittag.tichu.application.usecase

import mittag.core.domain.Circle
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.tichu.application.api.AbandonTichuMatch
import mittag.tichu.application.api.TichuMatchProgress
import mittag.tichu.domain.MatchStatus
import mittag.tichu.domain.MatchTotals
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.TichuMatch
import mittag.tichu.domain.TichuMatchRepository
import mittag.tichu.domain.matchTotals
import java.time.Instant
import tichu.rules.GameScore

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
        val (play, match, matchGames) = lockedMatch(circle, playId)
        val scores = scoreGames(matchGames)
        val (updatedPlay, updatedMatch) = change(play, match, matchTotals(scores))
        return save(updatedPlay, updatedMatch, matchGames, scores)
    }

    /**
     * Abandons the Match of [playId] in [circle] under its row lock, and answers the outcome. A running Match with no Game
     * is discarded: its Match is deleted, then its Play. Any other Match goes through [TichuMatch.abandon], which refuses a
     * Match that is not running; its Play is finished at [finishedAt] and its progress is answered.
     */
    fun abandon(circle: Circle, playId: PlayId, finishedAt: Instant): AbandonTichuMatch.Result {
        val (play, match, matchGames) = lockedMatch(circle, playId)
        if (match.status == MatchStatus.RUNNING && matchGames.isEmpty()) {
            matches.delete(playId)
            plays.delete(playId)
            return AbandonTichuMatch.Result.Discarded
        }
        val scores = scoreGames(matchGames)
        val progress = save(play.copy(finishedAt = finishedAt), match.abandon(), matchGames, scores)
        return AbandonTichuMatch.Result.Abandoned(progress)
    }

    /** The Match of [playId] with its Play and its Games, read under the Match's row lock. */
    private fun lockedMatch(circle: Circle, playId: PlayId): Triple<Play, TichuMatch, List<TichuGame>> {
        val (play, match) = findMatch(plays, matches, circle, playId, forUpdate = true)
        return Triple(play, match, games.findByPlayIds(listOf(play.id)))
    }

    private fun save(play: Play, match: TichuMatch, matchGames: List<TichuGame>, scores: List<GameScore>): TichuMatchProgress {
        plays.save(play)
        matches.save(match)
        return matchProgress(play, match, matchGames, players, scores)
    }
}

/** A change of a Match: from its Play, the Match and its totals, the Play and the Match to save. */
internal typealias MatchChange = (play: Play, match: TichuMatch, totals: MatchTotals) -> Pair<Play, TichuMatch>
