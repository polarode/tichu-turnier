package turnier.domain

import tichu.rules.GameFacts
import tichu.rules.PlayerFacts
import tichu.rules.RuleViolation
import tichu.rules.Side
import tichu.rules.TeamFacts
import tichu.rules.TeamScore
import tichu.rules.TichuCall
import tichu.rules.TichuRuleViolation
import tichu.rules.score as scoreGame
import turnier.vocabulary.GameValidationException

/**
 * The raw, recorded facts of one player in a game: finish [position] (null when the
 * player never finished, i.e. lost a double win), the [call] made, and the [bombs].
 * Position 1 = first out. Success is never recorded — it is derived (ADR 0004).
 */
data class PlayerResult(
    val playerId: PlayerId,
    val position: Int?,
    val call: TichuCall,
    val bombs: Int,
) {
    /** Derived, never recorded: a call is successful when the player finished first (ADR 0004). */
    val isSuccess: Boolean
        get() = call != TichuCall.NONE && position == 1
}

/**
 * The raw facts of one playing team in a game: its two players' results and the
 * team's [baseScore] (the only score entered; the two teams' base scores sum to 100).
 */
data class TeamResult(
    val teamId: TeamId,
    val baseScore: Int,
    val players: List<PlayerResult>,
)

/**
 * The derived outcome of a validated game (ADR 0004): per-player tichu success,
 * the double-win team if any, per-team total Tichu Points (base + bonuses) and
 * Victory Points. Purely derived — none of this is persisted as fact.
 */
data class GameOutcome(
    val tichuSuccesses: Set<PlayerId>,
    val doubleWinTeam: TeamId?,
    val teamPoints: Map<TeamId, Int>,
    val victoryPoints: Map<TeamId, Int>,
)

/**
 * Turnier's facade over the Tichu rules in backend/tichu-core (issue #99, S5a; #180).
 * It checks what only turnier can see (team and player count, player identity), hands
 * the positional facts to tichu-core for the Tichu rules, maps a rule violation to a
 * [GameValidationException] with its field, then zips the result back onto
 * TeamId/PlayerId and derives the Victory Points. No persistence, no Spring.
 */
object GameScoring {

    fun score(teams: List<TeamResult>, settings: TournamentSettings): GameOutcome {
        validateTeams(teams)
        val (first, second) = teams
        val game = GameFacts(first = first.toFacts(), second = second.toFacts())
        val result = try {
            scoreGame(game, settings.scoringRules())
        } catch (violation: TichuRuleViolation) {
            throw violation.toValidationException()
        }

        val teamScores = listOf(first to result.first, second to result.second)
        val tichuSuccesses = teamScores.flatMap { (team, score) -> team.successfulPlayers(score) }.toSet()
        val teamPoints = teamScores.associate { (team, score) -> team.teamId to score.gameScore }
        val doubleWinTeam = when (result.doubleWin) {
            Side.FIRST -> first.teamId
            Side.SECOND -> second.teamId
            null -> null
        }

        return GameOutcome(
            tichuSuccesses = tichuSuccesses,
            doubleWinTeam = doubleWinTeam,
            teamPoints = teamPoints,
            victoryPoints = victoryPoints(teamPoints, doubleWinTeam),
        )
    }

    /**
     * Victory Points for one game. A double win decides it outright: the winners get 3
     * and the losers 0, even if a failed call by the winners levels the TP totals.
     * Otherwise a tie gives 1 each and the higher total 2.
     */
    private fun victoryPoints(teamPoints: Map<TeamId, Int>, doubleWinTeam: TeamId?): Map<TeamId, Int> {
        val tie = teamPoints.values.distinct().size == 1
        return teamPoints.mapValues { (teamId, points) ->
            when {
                doubleWinTeam != null -> if (teamId == doubleWinTeam) 3 else 0
                tie -> 1
                points == teamPoints.values.max() -> 2
                else -> 0
            }
        }
    }

    /** The team's players by tichu-core position: the first player is position one of the team. */
    private fun TeamResult.toFacts(): TeamFacts = TeamFacts(
        baseScore = baseScore,
        first = players[0].toFacts(),
        second = players[1].toFacts(),
    )

    private fun PlayerResult.toFacts(): PlayerFacts = PlayerFacts(position, call, bombs)

    /** The ids of this team's players whose Tichu call succeeded, in seat order. */
    private fun TeamResult.successfulPlayers(score: TeamScore): List<PlayerId> = listOfNotNull(
        players[0].playerId.takeIf { score.first.tichuSuccess },
        players[1].playerId.takeIf { score.second.tichuSuccess },
    )

    /** Maps a tichu-core rule violation to the field the frontend highlights (API unchanged). */
    private fun TichuRuleViolation.toValidationException(): GameValidationException {
        val field = when (reason) {
            RuleViolation.DOUBLE_WIN_BASE_SCORE, RuleViolation.BASE_SCORE_SUM -> "baseScore"
            RuleViolation.DOUBLE_WIN_POSITIONS, RuleViolation.POSITIONS -> "position"
            RuleViolation.BOMBS -> "bombs"
        }
        return GameValidationException(field, message.orEmpty())
    }

    private fun validateTeams(teams: List<TeamResult>) {
        if (teams.size != 2) {
            throw GameValidationException("teams", "A game needs exactly 2 playing teams, got ${teams.size}")
        }
        for (team in teams) {
            if (team.players.size != 2) {
                throw GameValidationException(
                    "players",
                    "Team ${team.teamId.value} must field exactly 2 players, got ${team.players.size}",
                )
            }
            if (team.players.distinctBy { it.playerId }.size != 2) {
                throw GameValidationException(
                    "players",
                    "The two players of team ${team.teamId.value} must be distinct",
                )
            }
        }
        val (first, second) = teams
        val secondIds = second.players.map { it.playerId }.toSet()
        if (first.players.any { it.playerId in secondIds }) {
            throw GameValidationException("players", "A player may not play for both teams")
        }
    }
}
