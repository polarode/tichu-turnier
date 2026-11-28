package mittag.tichu

import tichu.rules.GameFacts
import tichu.rules.PlayerFacts
import tichu.rules.Side
import tichu.rules.TeamFacts
import tichu.rules.TichuCall
import tichu.rules.score
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Consumer contract: mittag scores games through tichu-core's public [score] seam with
 * the default ScoringRules (grand Tichu bonus 200, double win bonus 200). The expected
 * values are hand-worked from the Tichu rules, not recomputed from the code.
 */
class TichuScoringTest {

    private fun player(position: Int?, call: TichuCall = TichuCall.NONE, bombs: Int = 0) =
        PlayerFacts(position, call, bombs)

    @Test
    fun `double win with a successful grand tichu scores 200 bonus plus 200 grand tichu`() {
        // First team wins both places; player 1 called grand and finished first.
        // Base 0/0 is forced by the double win, so 0 + 200 (grand) + 200 (double win) = 400.
        val score = score(
            GameFacts(
                first = TeamFacts(0, player(1, TichuCall.GRAND), player(2)),
                second = TeamFacts(0, player(null), player(null)),
            ),
        )

        assertEquals(Side.FIRST, score.doubleWin)
        assertEquals(400, score.first.gameScore)
        assertEquals(0, score.second.gameScore)
        assertEquals(true, score.first.first.tichuSuccess)
    }

    @Test
    fun `failed grand tichu costs 200 under the default rules`() {
        // Player 2 called grand but did not finish first: 30 base - 200 = -170.
        // The second team has no call and keeps its 70 base.
        val score = score(
            GameFacts(
                first = TeamFacts(30, player(2, TichuCall.GRAND), player(4)),
                second = TeamFacts(70, player(1), player(3)),
            ),
        )

        assertEquals(null, score.doubleWin)
        assertEquals(-170, score.first.gameScore)
        assertEquals(70, score.second.gameScore)
        assertEquals(false, score.first.first.tichuSuccess)
    }
}
