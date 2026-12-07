package mittag.rebelprincess

import mittag.rebelprincess.domain.RebelPrincessRule
import mittag.rebelprincess.domain.RebelPrincessRuleViolation
import mittag.rebelprincess.domain.RoundCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Consumer contract: the Proposal total a Round Card allows, through the public
 * [RoundCard.proposalRange] seam. The expected values are hand-worked from the Rebel
 * Princess rules (cards per suit 9 / 10 / 10 / 12 for 3 / 4 / 5 / 6 players), not
 * recomputed from the code.
 */
class RoundCardTest {

    @Test
    fun `a plain card allows exactly cards per suit plus five`() {
        // Masquerade Ball is a plain card: 9 + 5 = 14 with 3 players, 10 + 5 = 15 with 4 or 5, 12 + 5 = 17 with 6.
        assertEquals(14..14, RoundCard.MASQUERADE_BALL.proposalRange(3))
        assertEquals(15..15, RoundCard.MASQUERADE_BALL.proposalRange(4))
        assertEquals(15..15, RoundCard.MASQUERADE_BALL.proposalRange(5))
        assertEquals(17..17, RoundCard.MASQUERADE_BALL.proposalRange(6))
    }

    @Test
    fun `pets revenge allows exactly two cards per suit plus five`() {
        // Pets count 1 each, so the Frog is 6 instead of 5: 2 * 9 + 5 = 23, 2 * 10 + 5 = 25, 2 * 12 + 5 = 29.
        assertEquals(23..23, RoundCard.PETS_REVENGE.proposalRange(3))
        assertEquals(25..25, RoundCard.PETS_REVENGE.proposalRange(4))
        assertEquals(25..25, RoundCard.PETS_REVENGE.proposalRange(5))
        assertEquals(29..29, RoundCard.PETS_REVENGE.proposalRange(6))
    }

    @Test
    fun `dancing queens allow from cards per suit plus five up to three cards per suit plus five`() {
        // A matched Prince and Queen pair counts 3, so the top end is 3 * 9 + 5 = 32, 3 * 10 + 5 = 35, 3 * 12 + 5 = 41.
        assertEquals(14..32, RoundCard.DANCING_QUEENS.proposalRange(3))
        assertEquals(15..35, RoundCard.DANCING_QUEENS.proposalRange(4))
        assertEquals(15..35, RoundCard.DANCING_QUEENS.proposalRange(5))
        assertEquals(17..41, RoundCard.DANCING_QUEENS.proposalRange(6))
    }

    @Test
    fun `bathroom break allows from cards per suit plus five up to two cards per suit plus five`() {
        // Princes double except for the leader(s), so the top end is 2 * 9 + 5 = 23, 2 * 10 + 5 = 25, 2 * 12 + 5 = 29.
        assertEquals(14..23, RoundCard.BATHROOM_BREAK.proposalRange(3))
        assertEquals(15..25, RoundCard.BATHROOM_BREAK.proposalRange(4))
        assertEquals(15..25, RoundCard.BATHROOM_BREAK.proposalRange(5))
        assertEquals(17..29, RoundCard.BATHROOM_BREAK.proposalRange(6))
    }

    @Test
    fun `single fairy allows exactly five at every player count`() {
        // Each Fairy counts -1, which brings the total back to a fixed 5 whatever the table size.
        assertEquals(5..5, RoundCard.SINGLE_FAIRY.proposalRange(3))
        assertEquals(5..5, RoundCard.SINGLE_FAIRY.proposalRange(4))
        assertEquals(5..5, RoundCard.SINGLE_FAIRY.proposalRange(5))
        assertEquals(5..5, RoundCard.SINGLE_FAIRY.proposalRange(6))
    }

    @Test
    fun `the same old story allows exactly five minus cards per suit`() {
        // Each Prince counts -1 and the Frog 5: 5 - 9 = -4, 5 - 10 = -5, 5 - 12 = -7.
        assertEquals(-4..-4, RoundCard.THE_SAME_OLD_STORY.proposalRange(3))
        assertEquals(-5..-5, RoundCard.THE_SAME_OLD_STORY.proposalRange(4))
        assertEquals(-5..-5, RoundCard.THE_SAME_OLD_STORY.proposalRange(5))
        assertEquals(-7..-7, RoundCard.THE_SAME_OLD_STORY.proposalRange(6))
    }

    @Test
    fun `secret bid allows from minus tricks per player up to cards per suit plus five`() {
        // A matched bid counts -1 Proposal per trick, and tricks per player are 4 * cards per suit / players:
        // 36 / 3 = 12, 40 / 4 = 10, 40 / 5 = 8, 48 / 6 = 8.
        assertEquals(-12..14, RoundCard.SECRET_BID.proposalRange(3))
        assertEquals(-10..15, RoundCard.SECRET_BID.proposalRange(4))
        assertEquals(-8..15, RoundCard.SECRET_BID.proposalRange(5))
        assertEquals(-8..17, RoundCard.SECRET_BID.proposalRange(6))
    }

    @Test
    fun `sum enchanted evening allows the usual total down to one Prince fewer per player`() {
        // Everyone lays a card below 8 aside before the first trick, a Prince among them if they choose,
        // and a Prince nobody wins scores nothing. The Frog is the 8, so it cannot go:
        // 14 - 3 = 11, 15 - 4 = 11, 15 - 5 = 10, 17 - 6 = 11.
        assertEquals(11..14, RoundCard.SUM_ENCHANTED_EVENING.proposalRange(3))
        assertEquals(11..15, RoundCard.SUM_ENCHANTED_EVENING.proposalRange(4))
        assertEquals(10..15, RoundCard.SUM_ENCHANTED_EVENING.proposalRange(5))
        assertEquals(11..17, RoundCard.SUM_ENCHANTED_EVENING.proposalRange(6))
    }

    @Test
    fun `a round rejects fewer than three players`() {
        val violation = assertFailsWith<RebelPrincessRuleViolation> {
            RoundCard.MASQUERADE_BALL.proposalRange(2)
        }

        assertEquals(RebelPrincessRule.PLAYER_COUNT, violation.reason)
    }

    @Test
    fun `a round rejects more than six players`() {
        val violation = assertFailsWith<RebelPrincessRuleViolation> {
            RoundCard.MASQUERADE_BALL.proposalRange(7)
        }

        assertEquals(RebelPrincessRule.PLAYER_COUNT, violation.reason)
    }

    @Test
    fun `every other card allows exactly cards per suit plus five`() {
        val plainCards = RoundCard.entries - setOf(
            RoundCard.PETS_REVENGE,
            RoundCard.DANCING_QUEENS,
            RoundCard.BATHROOM_BREAK,
            RoundCard.SINGLE_FAIRY,
            RoundCard.THE_SAME_OLD_STORY,
            RoundCard.SECRET_BID,
            RoundCard.SUM_ENCHANTED_EVENING,
        )

        assertEquals(21, plainCards.size)
        for (card in plainCards) {
            assertEquals(14..14, card.proposalRange(3), "$card with 3 players")
            assertEquals(15..15, card.proposalRange(4), "$card with 4 players")
            assertEquals(15..15, card.proposalRange(5), "$card with 5 players")
            assertEquals(17..17, card.proposalRange(6), "$card with 6 players")
        }
    }

    @Test
    fun `the round card keys are the stored names of ADR 0006`() {
        // Rounds store these names for good, so renaming one breaks stored history.
        assertEquals(
            listOf(
                "ONCE_UPON_A_TIME", "INVITATION", "MASQUERADE_BALL", "ROYAL_DECREE", "MUSICAL_CHAIRS",
                "PETS_REVENGE", "LATE_TO_THE_BALL", "POISONED_APPLE", "CRYSTAL_CLEAR", "UPSIDE_DOWN",
                "DANCING_QUEENS", "THE_PRINCE_ALWAYS_RINGS_TWICE", "WEDDING_GIFT", "AFTER_PARTY",
                "BATHROOM_BREAK", "SINGLE_FAIRY", "BLIND_MANS_BLUFF", "MIDNIGHT_MAKEOVER",
                "PASS_THE_BOUQUET", "HAGGLE_WITH_THE_HAG", "ODDS_AND_EVENS", "THE_SAME_OLD_STORY",
                "BEQUEATHED", "SURPRISE_WEDDING", "ITS_2_DRAFTY_IN_HERE", "POISONED_GIFT", "SECRET_BID",
                "SUM_ENCHANTED_EVENING",
            ),
            RoundCard.entries.map { it.name },
        )
    }
}
