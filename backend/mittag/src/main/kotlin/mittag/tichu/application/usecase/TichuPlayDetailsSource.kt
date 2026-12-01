package mittag.tichu.application.usecase

import mittag.core.domain.GameType
import mittag.core.domain.PlayDetails
import mittag.core.domain.PlayDetailsSource
import mittag.core.domain.PlayId
import mittag.tichu.domain.MatchTichuPlayDetails
import mittag.tichu.domain.StandaloneTichuPlayDetails
import mittag.tichu.domain.TICHU
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.TichuMatch
import mittag.tichu.domain.TichuMatchRepository
import mittag.tichu.domain.TichuSeatDetails
import mittag.tichu.domain.TichuTeamDetails
import mittag.tichu.domain.matchTotals
import mittag.tichu.domain.seatNumber
import mittag.tichu.domain.toFacts
import tichu.rules.GameScore
import tichu.rules.TichuRuleViolation
import tichu.rules.score

/**
 * The details of Tichu Plays for the Circle's lists, read in two batches: the Games and the Matches of all the Plays.
 * A Play with a Match gets a [MatchTichuPlayDetails] built from all its Games (none yet is 0:0); any other is a
 * Standalone Game and gets a [StandaloneTichuPlayDetails] from its one Game, with each Game Score recomputed by
 * tichu-core from the stored facts. A Play without a Game, a Game without two seats in each team, or facts tichu-core
 * refuses is an invariant breach that names the Play.
 */
class TichuPlayDetailsSource(
    private val games: TichuGameRepository,
    private val matches: TichuMatchRepository,
) : PlayDetailsSource {

    override val gameType: GameType = TICHU

    override fun detailsOf(playIds: Collection<PlayId>): Map<PlayId, PlayDetails> {
        val gamesByPlay = games.findByPlayIds(playIds).groupBy { it.playId }
        val matchesByPlay = matches.findByPlayIds(playIds).associateBy { it.playId }
        return playIds.associateWith { playId ->
            val playGames = gamesByPlay[playId].orEmpty()
            val match = matchesByPlay[playId]
            if (match != null) matchDetails(match, playGames) else standaloneDetails(playId, playGames)
        }
    }

    private fun matchDetails(match: TichuMatch, playGames: List<TichuGame>): MatchTichuPlayDetails {
        playGames.forEach { it.requireTwoSeatsPerTeam() }
        val totals = matchTotals(playGames.map { scored(match.playId, it) })
        return MatchTichuPlayDetails(
            target = match.target,
            status = match.status,
            winningSide = match.winningSide,
            totals = totals,
            gameCount = playGames.size,
        )
    }

    private fun standaloneDetails(playId: PlayId, playGames: List<TichuGame>): StandaloneTichuPlayDetails {
        val game = playGames.firstOrNull() ?: error("Tichu Play ${playId.value} has no Tichu Game")
        game.requireTwoSeatsPerTeam()
        val result = scored(playId, game)
        return StandaloneTichuPlayDetails(
            beschiss = game.beschiss,
            doubleWin = result.doubleWin != null,
            teams = listOf(
                TichuTeamDetails(baseScore = game.teams[0].baseScore, score = result.first.gameScore),
                TichuTeamDetails(baseScore = game.teams[1].baseScore, score = result.second.gameScore),
            ),
            seats = game.teams.flatMapIndexed { teamIndex, team ->
                team.seats.mapIndexed { seatInTeam, seat ->
                    TichuSeatDetails(seatNumber(teamIndex, seatInTeam), seat.position, seat.call, seat.bombs)
                }
            }.sortedBy { it.seat },
        )
    }

    /**
     * The Game Score of [game] by tichu-core, the one place this source scores. Facts tichu-core refuses are an invariant
     * breach of the Play [playId]; error() cannot carry a cause, so the violation is attached by hand.
     */
    private fun scored(playId: PlayId, game: TichuGame): GameScore = try {
        score(game.toFacts())
    } catch (violation: TichuRuleViolation) {
        throw IllegalStateException("Tichu Play ${playId.value} stores facts tichu-core refuses", violation)
    }

    private fun TichuGame.requireTwoSeatsPerTeam() {
        if (teams.size != 2 || teams.any { it.seats.size != 2 }) {
            error("Tichu Play ${playId.value} stores a team without exactly two seats")
        }
    }
}
