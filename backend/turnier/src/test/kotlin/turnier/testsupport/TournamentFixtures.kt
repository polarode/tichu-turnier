package turnier.testsupport

import turnier.domain.Game
import turnier.domain.GameKey
import turnier.domain.Player
import turnier.domain.PlayerId
import turnier.domain.PlayerResult
import turnier.domain.Team
import turnier.domain.TeamId
import turnier.domain.TeamResult
import turnier.domain.TichuCall
import turnier.domain.TournamentId
import turnier.domain.TournamentSettings

/**
 * Builders for tournament fixture data shared by use-case and integration tests.
 * Fixture data, not behaviour under test: ids follow one scheme (team `x` fields
 * players `x-1` and `x-2`) so games can reference players by their team id.
 */

/** A team [id] of [tournamentId] with its two players `id-1` and `id-2`. */
fun teamOf(tournamentId: TournamentId, id: String, name: String = "Team $id"): Team = Team(
    id = TeamId(id),
    tournamentId = tournamentId,
    name = name,
    players = listOf(
        Player(PlayerId("$id-1"), tournamentId, TeamId(id), "$name one"),
        Player(PlayerId("$id-2"), tournamentId, TeamId(id), "$name two"),
    ),
)

/**
 * A game at [key] decided by base score alone: [first] takes [firstBase] of the 100
 * base points and its players finish first and third; no calls, no bombs.
 */
fun baseScoreGame(key: GameKey, first: TeamId, second: TeamId, firstBase: Int): Game = Game.record(
    key,
    listOf(
        TeamResult(first, firstBase, listOf(
            PlayerResult(PlayerId("${first.value}-1"), 1, TichuCall.NONE, 0),
            PlayerResult(PlayerId("${first.value}-2"), 3, TichuCall.NONE, 0),
        )),
        TeamResult(second, 100 - firstBase, listOf(
            PlayerResult(PlayerId("${second.value}-1"), 2, TichuCall.NONE, 0),
            PlayerResult(PlayerId("${second.value}-2"), 4, TichuCall.NONE, 0),
        )),
    ),
    beschiss = false,
    settings = TournamentSettings(),
)
