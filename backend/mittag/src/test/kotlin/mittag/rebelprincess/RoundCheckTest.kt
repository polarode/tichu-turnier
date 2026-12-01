package mittag.rebelprincess

import mittag.rebelprincess.domain.RebelPrincessRule
import mittag.rebelprincess.domain.RebelPrincessRuleViolation
import mittag.rebelprincess.domain.RoundCard
import mittag.rebelprincess.domain.checkRound
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Consumer contract: a Round's Proposals checked against its Round Card through the public
 * [checkRound] seam. The expected outcomes are hand-worked from the Rebel Princess rules
 * (the Proposal sum bounds of each Round Card, see RoundCardTest), not recomputed from the code.
 */
class RoundCheckTest {

    @Test
    fun `a plain card round whose proposals sum to the allowed total passes`() {
        // 4 players, Masquerade Ball allows exactly 15: 3 + 5 + 7 + 0 = 15.
        checkRound(RoundCard.MASQUERADE_BALL, listOf(3, 5, 7, 0))
    }

    @Test
    fun `a plain card round one above the allowed total is rejected`() {
        // 3 + 5 + 7 + 1 = 16, but Masquerade Ball allows exactly 15 with 4 players.
        val violation = assertFailsWith<RebelPrincessRuleViolation> {
            checkRound(RoundCard.MASQUERADE_BALL, listOf(3, 5, 7, 1))
        }

        assertEquals(RebelPrincessRule.PROPOSAL_SUM, violation.reason)
    }

    @Test
    fun `a plain card round one below the allowed total is rejected`() {
        // 3 + 5 + 6 + 0 = 14, but Masquerade Ball allows exactly 15 with 4 players.
        val violation = assertFailsWith<RebelPrincessRuleViolation> {
            checkRound(RoundCard.MASQUERADE_BALL, listOf(3, 5, 6, 0))
        }

        assertEquals(RebelPrincessRule.PROPOSAL_SUM, violation.reason)
    }

    @Test
    fun `negative proposals are accepted when the sum is allowed`() {
        // Single Fairy allows exactly 5 with 3 players: -2 + 0 + 7 = 5, and the negative -2 is fine.
        checkRound(RoundCard.SINGLE_FAIRY, listOf(-2, 0, 7))
    }

    @Test
    fun `dancing queens accept the upper edge of their range`() {
        // 3 players allow 14..32, so 0 + 0 + 32 = 32 is the top edge and passes.
        checkRound(RoundCard.DANCING_QUEENS, listOf(0, 0, 32))
    }

    @Test
    fun `dancing queens reject one above the upper edge`() {
        // 0 + 0 + 33 = 33 is one above the 14..32 range for 3 players.
        val violation = assertFailsWith<RebelPrincessRuleViolation> {
            checkRound(RoundCard.DANCING_QUEENS, listOf(0, 0, 33))
        }

        assertEquals(RebelPrincessRule.PROPOSAL_SUM, violation.reason)
    }

    @Test
    fun `dancing queens accept the lower edge of their range`() {
        // 3 players allow 14..32, so 0 + 0 + 14 = 14 is the bottom edge and passes.
        checkRound(RoundCard.DANCING_QUEENS, listOf(0, 0, 14))
    }

    @Test
    fun `dancing queens reject one below the lower edge`() {
        // 0 + 0 + 13 = 13 is one below the 14..32 range for 3 players.
        val violation = assertFailsWith<RebelPrincessRuleViolation> {
            checkRound(RoundCard.DANCING_QUEENS, listOf(0, 0, 13))
        }

        assertEquals(RebelPrincessRule.PROPOSAL_SUM, violation.reason)
    }

    @Test
    fun `secret bid accepts the negative edge of its range`() {
        // 5 players allow -8..15, so -8 + 0 + 0 + 0 + 0 = -8 is the bottom edge and passes.
        checkRound(RoundCard.SECRET_BID, listOf(-8, 0, 0, 0, 0))
    }

    @Test
    fun `secret bid rejects one below the negative edge`() {
        // -9 + 0 + 0 + 0 + 0 = -9 is one below the -8..15 range for 5 players.
        val violation = assertFailsWith<RebelPrincessRuleViolation> {
            checkRound(RoundCard.SECRET_BID, listOf(-9, 0, 0, 0, 0))
        }

        assertEquals(RebelPrincessRule.PROPOSAL_SUM, violation.reason)
    }

    @Test
    fun `a round with two proposals is rejected for its player count`() {
        val violation = assertFailsWith<RebelPrincessRuleViolation> {
            checkRound(RoundCard.MASQUERADE_BALL, listOf(7, 8))
        }

        assertEquals(RebelPrincessRule.PLAYER_COUNT, violation.reason)
    }

    @Test
    fun `a round with seven proposals is rejected for its player count`() {
        val violation = assertFailsWith<RebelPrincessRuleViolation> {
            checkRound(RoundCard.MASQUERADE_BALL, listOf(2, 2, 2, 2, 2, 2, 2))
        }

        assertEquals(RebelPrincessRule.PLAYER_COUNT, violation.reason)
    }
}
