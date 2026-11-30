package mittag.tichu.application.usecase

import mittag.core.domain.GameType
import mittag.core.domain.PlayDetails
import mittag.core.domain.PlayDetailsSource
import mittag.core.domain.PlayId
import mittag.tichu.domain.TICHU
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.TichuPlayDetails
import mittag.tichu.domain.TichuSeatDetails
import mittag.tichu.domain.TichuTeamDetails
import mittag.tichu.domain.seatNumber
import mittag.tichu.domain.toFacts
import tichu.rules.TichuRuleViolation
import tichu.rules.score

/**
 * The details of Tichu Plays for the Circle's lists, read in one batch. Each Game Score is recomputed by tichu-core from
 * the stored facts. A Play without a Game, a Game without two seats in each team, or facts tichu-core refuses is an
 * invariant breach that names the Play.
 */
class TichuPlayDetailsSource(
    private val games: TichuGameRepository,
) : PlayDetailsSource {

    override val gameType: GameType = TICHU

    override fun detailsOf(playIds: Collection<PlayId>): Map<PlayId, PlayDetails> {
        val gamesById = games.findByPlayIds(playIds).associateBy { it.playId }
        return playIds.associateWith { playId ->
            val game = gamesById[playId] ?: error("Tichu Play ${playId.value} has no Tichu Game")
            game.details()
        }
    }

    private fun TichuGame.details(): TichuPlayDetails {
        if (teams.size != 2 || teams.any { it.seats.size != 2 }) {
            error("Tichu Play ${playId.value} stores a team without exactly two seats")
        }
        // error() cannot carry a cause, so the tichu-core violation is attached by hand.
        val result = try {
            score(toFacts())
        } catch (violation: TichuRuleViolation) {
            throw IllegalStateException("Tichu Play ${playId.value} stores facts tichu-core refuses", violation)
        }
        return TichuPlayDetails(
            beschiss = beschiss,
            doubleWin = result.doubleWin != null,
            teams = listOf(
                TichuTeamDetails(baseScore = teams[0].baseScore, score = result.first.gameScore),
                TichuTeamDetails(baseScore = teams[1].baseScore, score = result.second.gameScore),
            ),
            seats = teams.flatMapIndexed { teamIndex, team ->
                team.seats.mapIndexed { seatInTeam, seat ->
                    TichuSeatDetails(seatNumber(teamIndex, seatInTeam), seat.position, seat.call, seat.bombs)
                }
            }.sortedBy { it.seat },
        )
    }
}
