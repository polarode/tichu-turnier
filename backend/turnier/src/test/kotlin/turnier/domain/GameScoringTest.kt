package turnier.domain

import tichu.rules.TichuCall
import turnier.vocabulary.ErrorCode
import turnier.vocabulary.GameValidationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Unit tests for the game scoring facade (issue #99, S5a; delegation to tichu-core in
 * #180). All tests work at the public seam [GameScoring.score]; no Spring, no persistence.
 * The Tichu rules themselves are tested in tichu-core.
 */
class GameScoringTest {

    private val settings = TournamentSettings()

    private val players = listOf("a", "b", "c", "d").map { PlayerId(it) }
    private var nextPlayer = 0

    private fun playerResult(position: Int?, call: TichuCall = TichuCall.NONE, bombs: Int = 0) =
        PlayerResult(players[nextPlayer++], position, call, bombs)

    /** Scores the game and returns the rejection, checking its stable code too. */
    private fun rejection(teams: List<TeamResult>): GameValidationException {
        val error = assertFailsWith<GameValidationException> { GameScoring.score(teams, settings) }
        assertEquals(ErrorCode.GAME_VALIDATION_INVALID, error.code)
        return error
    }

    @Test
    fun `plain game derives bonuses, total TP and VP from raw facts`() {
        val outcome = GameScoring.score(
            teams = listOf(
                TeamResult(TeamId("t1"), baseScore = 60, players = listOf(playerResult(1, TichuCall.SMALL), playerResult(3))),
                TeamResult(TeamId("t2"), baseScore = 40, players = listOf(playerResult(2), playerResult(4))),
            ),
            settings = settings,
        )

        assertEquals(160, outcome.teamPoints[TeamId("t1")])
        assertEquals(40, outcome.teamPoints[TeamId("t2")])
        assertEquals(2, outcome.victoryPoints[TeamId("t1")])
        assertEquals(0, outcome.victoryPoints[TeamId("t2")])
        assertEquals(null, outcome.doubleWinTeam)
    }

    @Test
    fun `tie on total TP awards one victory point to each team`() {
        // A symmetric tie: both teams 50 base, no bonuses. Ties need not be 50-50
        // base in general — bonuses can equalize — but the plain case pins the VP rule.
        val outcome = GameScoring.score(
            teams = listOf(
                TeamResult(TeamId("t1"), 50, listOf(playerResult(1), playerResult(3))),
                TeamResult(TeamId("t2"), 50, listOf(playerResult(2), playerResult(4))),
            ),
            settings = settings,
        )

        assertEquals(1, outcome.victoryPoints[TeamId("t1")])
        assertEquals(1, outcome.victoryPoints[TeamId("t2")])
    }

    @Test
    fun `double win forces base 0 0, sets 200 bonus and 3 VP, losers have no position`() {
        val outcome = GameScoring.score(
            teams = listOf(
                TeamResult(TeamId("t1"), 0, listOf(playerResult(1, bombs = 1), playerResult(2))),
                TeamResult(TeamId("t2"), 0, listOf(playerResult(null, bombs = 2), playerResult(null, bombs = 3))),
            ),
            settings = settings,
        )

        assertEquals(TeamId("t1"), outcome.doubleWinTeam)
        assertEquals(200, outcome.teamPoints[TeamId("t1")])
        assertEquals(0, outcome.teamPoints[TeamId("t2")])
        assertEquals(3, outcome.victoryPoints[TeamId("t1")])
        assertEquals(0, outcome.victoryPoints[TeamId("t2")])
        assertEquals(emptySet(), outcome.tichuSuccesses)
    }

    @Test
    fun `double win is recognised when the team's second player finished first`() {
        val outcome = GameScoring.score(
            teams = listOf(
                TeamResult(TeamId("t1"), 0, listOf(playerResult(2), playerResult(1, TichuCall.SMALL))),
                TeamResult(TeamId("t2"), 0, listOf(playerResult(null), playerResult(null))),
            ),
            settings = settings,
        )

        assertEquals(TeamId("t1"), outcome.doubleWinTeam)
        // 0 base + 100 small tichu + 200 double win.
        assertEquals(300, outcome.teamPoints[TeamId("t1")])
        assertEquals(setOf(PlayerId("b")), outcome.tichuSuccesses)
    }

    @Test
    fun `multiple players may call tichu in the same game`() {
        val outcome = GameScoring.score(
            teams = listOf(
                TeamResult(TeamId("t1"), 40, listOf(playerResult(1, TichuCall.SMALL), playerResult(3))),
                TeamResult(TeamId("t2"), 60, listOf(playerResult(2, TichuCall.GRAND), playerResult(4))),
            ),
            settings = settings,
        )

        // t2's grand call failed (position 2): -200. t1's small succeeded: +100.
        assertEquals(140, outcome.teamPoints[TeamId("t1")])
        assertEquals(-140, outcome.teamPoints[TeamId("t2")])
        assertEquals(setOf(players[0]), outcome.tichuSuccesses)
    }

    // --- validation: teams and players (turnier's own checks, before the core) ---

    @Test
    fun `rejects a game without exactly two teams under field teams`() {
        val error = rejection(
            listOf(TeamResult(TeamId("t1"), 50, listOf(playerResult(1), playerResult(3)))),
        )

        assertEquals("teams", error.field)
        assertEquals("A game needs exactly 2 playing teams, got 1", error.message)
    }

    @Test
    fun `rejects a team without exactly two players under field players`() {
        val error = rejection(
            listOf(
                TeamResult(TeamId("t1"), 50, listOf(playerResult(1), playerResult(3))),
                TeamResult(TeamId("t2"), 50, listOf(playerResult(2))),
            ),
        )

        assertEquals("players", error.field)
        assertEquals("Team t2 must field exactly 2 players, got 1", error.message)
    }

    @Test
    fun `rejects a team whose two players are the same player under field players`() {
        val twin = PlayerId("twin")
        val error = rejection(
            listOf(
                TeamResult(TeamId("t1"), 50, listOf(PlayerResult(twin, 1, TichuCall.NONE, 0), PlayerResult(twin, 3, TichuCall.NONE, 0))),
                TeamResult(TeamId("t2"), 50, listOf(playerResult(2), playerResult(4))),
            ),
        )

        assertEquals("players", error.field)
        assertEquals("The two players of team t1 must be distinct", error.message)
    }

    @Test
    fun `rejects the same player on both teams under field players`() {
        val shared = PlayerId("shared")
        val error = rejection(
            listOf(
                TeamResult(TeamId("t1"), 50, listOf(PlayerResult(shared, 1, TichuCall.NONE, 0), playerResult(3))),
                TeamResult(TeamId("t2"), 50, listOf(PlayerResult(shared, 2, TichuCall.NONE, 0), playerResult(4))),
            ),
        )

        assertEquals("players", error.field)
        assertEquals("A player may not play for both teams", error.message)
    }

    // --- validation: one test per RuleViolation, asserting the field it maps to ---

    @Test
    fun `base score sum violation is reported under field baseScore`() {
        val error = rejection(
            listOf(
                TeamResult(TeamId("t1"), 60, listOf(playerResult(1), playerResult(3))),
                TeamResult(TeamId("t2"), 50, listOf(playerResult(2), playerResult(4))),
            ),
        )

        assertEquals("baseScore", error.field)
        assertEquals("The two teams' base scores must sum to 100", error.message)
    }

    @Test
    fun `double win with non-zero base scores is reported under field baseScore`() {
        val error = rejection(
            listOf(
                TeamResult(TeamId("t1"), 50, listOf(playerResult(1), playerResult(2))),
                TeamResult(TeamId("t2"), 50, listOf(playerResult(null), playerResult(null))),
            ),
        )

        assertEquals("baseScore", error.field)
        assertEquals("A double win forces base scores 0/0", error.message)
    }

    @Test
    fun `partial double win where a loser still has a position is reported under field position`() {
        // Base 0/0 so the base-score check passes and the position check is the one reached.
        val error = rejection(
            listOf(
                TeamResult(TeamId("t1"), 0, listOf(playerResult(1), playerResult(2))),
                TeamResult(TeamId("t2"), 0, listOf(playerResult(3), playerResult(4))),
            ),
        )

        assertEquals("position", error.field)
        assertEquals("In a double win the winners hold positions 1 and 2", error.message)
    }

    @Test
    fun `duplicate positions outside a double win are reported under field position`() {
        val error = rejection(
            listOf(
                TeamResult(TeamId("t1"), 50, listOf(playerResult(1), playerResult(1))),
                TeamResult(TeamId("t2"), 50, listOf(playerResult(3), playerResult(4))),
            ),
        )

        assertEquals("position", error.field)
        assertEquals("Positions must be unique 1..4 without gaps", error.message)
    }

    @Test
    fun `position gap outside a double win is reported under field position`() {
        val error = rejection(
            listOf(
                TeamResult(TeamId("t1"), 50, listOf(playerResult(1), playerResult(3))),
                TeamResult(TeamId("t2"), 50, listOf(playerResult(3), playerResult(4))),
            ),
        )

        assertEquals("position", error.field)
        assertEquals("Positions must be unique 1..4 without gaps", error.message)
    }

    @Test
    fun `bomb count outside 0 to 3 is reported under field bombs`() {
        val error = rejection(
            listOf(
                TeamResult(TeamId("t1"), 50, listOf(playerResult(1, bombs = 5), playerResult(3))),
                TeamResult(TeamId("t2"), 50, listOf(playerResult(2), playerResult(4))),
            ),
        )

        assertEquals("bombs", error.field)
        assertEquals("Bomb count must be between 0 and 3", error.message)
    }

    // --- settings reach the rules ---

    @Test
    fun `grand tichu is worth the tournament's bonus, here 100 like a small tichu`() {
        val outcome = GameScoring.score(
            teams = listOf(
                TeamResult(TeamId("t1"), 50, listOf(playerResult(1, TichuCall.GRAND), playerResult(3))),
                TeamResult(TeamId("t2"), 50, listOf(playerResult(2, TichuCall.GRAND), playerResult(4))),
            ),
            settings = TournamentSettings(grandTichuBonus = 100),
        )

        assertEquals(setOf(PlayerId("a")), outcome.tichuSuccesses)
        // 50 base + 100 successful grand; 50 base - 100 failed grand.
        assertEquals(150, outcome.teamPoints[TeamId("t1")])
        assertEquals(-50, outcome.teamPoints[TeamId("t2")])
    }

    @Test
    fun `double win is worth the tournament's bonus, here 100`() {
        val outcome = GameScoring.score(
            teams = listOf(
                TeamResult(TeamId("t1"), 0, listOf(playerResult(1, TichuCall.SMALL), playerResult(2))),
                TeamResult(TeamId("t2"), 0, listOf(playerResult(null), playerResult(null))),
            ),
            settings = TournamentSettings(doubleWinBonus = 100),
        )

        // 0 base + 100 small tichu + 100 double win; the extra victory point is unchanged.
        assertEquals(200, outcome.teamPoints[TeamId("t1")])
        assertEquals(0, outcome.teamPoints[TeamId("t2")])
        assertEquals(3, outcome.victoryPoints[TeamId("t1")])
    }

    // --- victory points ---

    @Test
    fun `double win with a failed call levelling TP still leaves the losers without a tie point`() {
        val outcome = GameScoring.score(
            teams = listOf(
                TeamResult(TeamId("t1"), 0, listOf(playerResult(2, TichuCall.GRAND), playerResult(1))),
                TeamResult(TeamId("t2"), 0, listOf(playerResult(null), playerResult(null))),
            ),
            settings = settings,
        )

        // 0 base - 200 failed grand + 200 double win = 0, level with the losers' 0.
        assertEquals(0, outcome.teamPoints[TeamId("t1")])
        assertEquals(0, outcome.teamPoints[TeamId("t2")])
        assertEquals(3, outcome.victoryPoints[TeamId("t1")])
        assertEquals(0, outcome.victoryPoints[TeamId("t2")])
    }
}
