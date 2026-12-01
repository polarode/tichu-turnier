package mittag.tichu.application.usecase

import mittag.core.domain.Player
import mittag.tichu.application.api.RecordTichuGame
import mittag.tichu.application.api.RecordedSeat
import mittag.tichu.application.api.RecordedTeam
import mittag.tichu.domain.GuestOccupant
import mittag.tichu.domain.PlayerOccupant
import mittag.tichu.domain.SeatOccupant
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuSeat
import mittag.tichu.domain.TichuTeam
import mittag.tichu.domain.gameFacts
import mittag.tichu.domain.seatNumber
import mittag.tichu.vocabulary.GameInvalidException
import tichu.rules.GameScore
import tichu.rules.RuleViolation
import tichu.rules.TichuRuleViolation
import tichu.rules.score

/*
 * Turning a Game's input into the stored teams, and scoring them with tichu-core. Shared by the Standalone Game and the
 * Games of a Match.
 */

/** The two teams of a Game with each seat's occupant: [occupants] is in seat order, as resolveLineUp returns it. */
internal fun buildTeams(teams: List<RecordTichuGame.Team>, occupants: List<SeatOccupant>): List<TichuTeam> =
    teams.mapIndexed { teamIndex, team ->
        TichuTeam(
            baseScore = team.baseScore,
            seats = team.seats.mapIndexed { seatIndex, seat ->
                val number = seatNumber(teamIndex, seatIndex)
                TichuSeat(number, occupants[number], seat.position, seat.call, seat.bombs)
            },
        )
    }

/** Scores the two teams with tichu-core; a broken rule becomes a [GameInvalidException] on its field. */
internal fun scoreTichuGame(beschiss: Boolean, teams: List<TichuTeam>): GameScore = try {
    score(gameFacts(beschiss, teams))
} catch (violation: TichuRuleViolation) {
    throw violation.toGameInvalid()
}

/** The Game Score of each Game of a Match, in the order given: each Game is scored once, by [scoreTichuGame]. */
internal fun scoreGames(games: List<TichuGame>): List<GameScore> =
    games.map { scoreTichuGame(it.beschiss, it.teams) }

/** Maps a tichu-core rule violation to the field the frontend highlights, as turnier does. */
private fun TichuRuleViolation.toGameInvalid(): GameInvalidException {
    val field = when (reason) {
        RuleViolation.DOUBLE_WIN_BASE_SCORE, RuleViolation.BASE_SCORE_SUM -> "baseScore"
        RuleViolation.DOUBLE_WIN_POSITIONS, RuleViolation.POSITIONS -> "position"
        RuleViolation.BOMBS -> "bombs"
    }
    return GameInvalidException(field, message.orEmpty())
}

/**
 * The teams of a recorded Game as the API shows them: each base score with its derived [score], and each seat with its
 * Player's current name looked up in [playersById], or its Guest name.
 */
internal fun recordedTeams(teams: List<TichuTeam>, score: GameScore, playersById: Map<String, Player>): List<RecordedTeam> {
    val gameScores = listOf(score.first, score.second).map { it.gameScore }
    return teams.mapIndexed { teamIndex, team ->
        RecordedTeam(
            baseScore = team.baseScore,
            score = gameScores[teamIndex],
            seats = team.seats.map { seat ->
                val occupant = seat.occupant
                RecordedSeat(
                    seat = seat.seat,
                    player = (occupant as? PlayerOccupant)?.let { playersById.getValue(it.playerId.value) },
                    guestName = (occupant as? GuestOccupant)?.guestName,
                    position = seat.position,
                    call = seat.call,
                    bombs = seat.bombs,
                )
            },
        )
    }
}
