package tichu.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Unit tests for the pure Tichu scoring rules. All tests work at the public seam
 * [score]; no Spring, no persistence.
 */
class ScoringTest {

    private fun player(position: Int?, call: TichuCall = TichuCall.NONE, bombs: Int = 0) =
        PlayerFacts(position, call, bombs)

    @Test
    fun `plain game derives bonuses and game scores from raw facts`() {
        val score = score(
            GameFacts(
                first = TeamFacts(60, player(1, TichuCall.SMALL), player(3)),
                second = TeamFacts(40, player(2), player(4)),
            ),
        )

        assertEquals(160, score.first.gameScore)
        assertEquals(40, score.second.gameScore)
        assertEquals(null, score.doubleWin)
    }

    @Test
    fun `successful grand tichu yields plus 200, failed yields minus 200`() {
        val score = score(
            GameFacts(
                first = TeamFacts(30, player(1, TichuCall.GRAND), player(3)),
                second = TeamFacts(70, player(2), player(4, TichuCall.GRAND)),
            ),
        )

        assertEquals(230, score.first.gameScore)
        assertEquals(-130, score.second.gameScore)
    }

    @Test
    fun `failed small tichu yields minus 100`() {
        val score = score(
            GameFacts(
                first = TeamFacts(80, player(2, TichuCall.SMALL), player(4)),
                second = TeamFacts(20, player(1), player(3)),
            ),
        )

        assertEquals(-20, score.first.gameScore)
        assertEquals(20, score.second.gameScore)
    }

    @Test
    fun `equal game scores are reported as they are, a tie needs no winner`() {
        // A symmetric tie: both teams 50 base, no bonuses. The tournament decides what a
        // tie is worth; the core only reports the two equal Game Scores.
        val score = score(
            GameFacts(
                first = TeamFacts(50, player(1), player(3)),
                second = TeamFacts(50, player(2), player(4)),
            ),
        )

        assertEquals(50, score.first.gameScore)
        assertEquals(50, score.second.gameScore)
        assertEquals(null, score.doubleWin)
    }

    @Test
    fun `double win forces base 0 0, sets 200 bonus, losers have no position`() {
        val score = score(
            GameFacts(
                first = TeamFacts(0, player(1, bombs = 1), player(2)),
                second = TeamFacts(0, player(null, bombs = 2), player(null, bombs = 3)),
            ),
        )

        assertEquals(Side.FIRST, score.doubleWin)
        assertEquals(200, score.first.gameScore)
        assertEquals(0, score.second.gameScore)
        assertEquals(false, score.first.first.tichuSuccess)
        assertEquals(false, score.first.second.tichuSuccess)
    }

    @Test
    fun `double win is recognised when the team's second player finished first`() {
        val score = score(
            GameFacts(
                first = TeamFacts(0, player(2), player(1, TichuCall.SMALL)),
                second = TeamFacts(0, player(null), player(null)),
            ),
        )

        assertEquals(Side.FIRST, score.doubleWin)
        // 0 base + 100 small tichu + 200 double win.
        assertEquals(300, score.first.gameScore)
        assertEquals(false, score.first.first.tichuSuccess)
        assertEquals(true, score.first.second.tichuSuccess)
    }

    @Test
    fun `multiple players may call tichu in the same game`() {
        val score = score(
            GameFacts(
                first = TeamFacts(40, player(1, TichuCall.SMALL), player(3)),
                second = TeamFacts(60, player(2, TichuCall.GRAND), player(4)),
            ),
        )

        // t2's grand call failed (position 2): -200. t1's small succeeded: +100.
        assertEquals(140, score.first.gameScore)
        assertEquals(-140, score.second.gameScore)
        assertEquals(true, score.first.first.tichuSuccess)
        assertEquals(false, score.second.first.tichuSuccess)
    }

    @Test
    fun `grand tichu is worth the rules' bonus, here 100 like a small tichu`() {
        val score = score(
            GameFacts(
                first = TeamFacts(50, player(1, TichuCall.GRAND), player(3)),
                second = TeamFacts(50, player(2, TichuCall.GRAND), player(4)),
            ),
            ScoringRules(grandTichuBonus = 100),
        )

        assertEquals(true, score.first.first.tichuSuccess)
        // 50 base + 100 successful grand; 50 base - 100 failed grand.
        assertEquals(150, score.first.gameScore)
        assertEquals(-50, score.second.gameScore)
    }

    @Test
    fun `double win is worth the rules' bonus, here 100`() {
        val score = score(
            GameFacts(
                first = TeamFacts(0, player(1, TichuCall.SMALL), player(2)),
                second = TeamFacts(0, player(null), player(null)),
            ),
            ScoringRules(doubleWinBonus = 100),
        )

        // 0 base + 100 small tichu + 100 double win.
        assertEquals(200, score.first.gameScore)
        assertEquals(0, score.second.gameScore)
        assertEquals(Side.FIRST, score.doubleWin)
    }

    @Test
    fun `successful grand tichu by a double-win winner stacks both bonuses`() {
        val score = score(
            GameFacts(
                first = TeamFacts(0, player(1, TichuCall.GRAND), player(2)),
                second = TeamFacts(0, player(null), player(null)),
            ),
        )

        // 0 base + 200 grand + 200 double win.
        assertEquals(400, score.first.gameScore)
        assertEquals(0, score.second.gameScore)
    }

    @Test
    fun `failed grand tichu by a double-win loser is still penalized`() {
        val score = score(
            GameFacts(
                first = TeamFacts(0, player(1), player(2)),
                second = TeamFacts(0, player(null, TichuCall.GRAND), player(null)),
            ),
        )

        // The loser never finished, so the call failed: 0 base - 200 penalty.
        assertEquals(200, score.first.gameScore)
        assertEquals(-200, score.second.gameScore)
    }

    @Test
    fun `double win with a failed call levelling the scores still reports the double win`() {
        val score = score(
            GameFacts(
                first = TeamFacts(0, player(2, TichuCall.GRAND), player(1)),
                second = TeamFacts(0, player(null), player(null)),
            ),
        )

        // 0 base - 200 failed grand + 200 double win = 0, level with the losers' 0.
        assertEquals(Side.FIRST, score.doubleWin)
        assertEquals(0, score.first.gameScore)
        assertEquals(0, score.second.gameScore)
    }

    // --- validation: one case per RuleViolation ---

    @Test
    fun `rejects double win with non-zero base scores`() {
        val violation = assertFailsWith<TichuRuleViolation> {
            score(
                GameFacts(
                    first = TeamFacts(50, player(1), player(2)),
                    second = TeamFacts(50, player(null), player(null)),
                ),
            )
        }

        assertEquals(RuleViolation.DOUBLE_WIN_BASE_SCORE, violation.reason)
    }

    @Test
    fun `rejects base scores not summing to 100`() {
        val violation = assertFailsWith<TichuRuleViolation> {
            score(
                GameFacts(
                    first = TeamFacts(60, player(1), player(3)),
                    second = TeamFacts(50, player(2), player(4)),
                ),
            )
        }

        assertEquals(RuleViolation.BASE_SCORE_SUM, violation.reason)
    }

    @Test
    fun `rejects double win where a loser still has a position`() {
        // Base 0/0 so the base-score check passes and the positions check is the one that fails.
        val violation = assertFailsWith<TichuRuleViolation> {
            score(
                GameFacts(
                    first = TeamFacts(0, player(1), player(2)),
                    second = TeamFacts(0, player(3), player(4)),
                ),
            )
        }

        assertEquals(RuleViolation.DOUBLE_WIN_POSITIONS, violation.reason)
    }

    @Test
    fun `rejects a position gap outside a double win`() {
        val violation = assertFailsWith<TichuRuleViolation> {
            score(
                GameFacts(
                    first = TeamFacts(50, player(1), player(3)),
                    second = TeamFacts(50, player(3), player(4)),
                ),
            )
        }

        assertEquals(RuleViolation.POSITIONS, violation.reason)
    }

    @Test
    fun `rejects bomb count outside 0 to 3`() {
        val violation = assertFailsWith<TichuRuleViolation> {
            score(
                GameFacts(
                    first = TeamFacts(50, player(1, bombs = 5), player(3)),
                    second = TeamFacts(50, player(2), player(4)),
                ),
            )
        }

        assertEquals(RuleViolation.BOMBS, violation.reason)
    }
}
