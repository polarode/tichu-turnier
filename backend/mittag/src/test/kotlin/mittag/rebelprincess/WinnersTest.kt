package mittag.rebelprincess

import mittag.core.domain.GuestParticipant
import mittag.core.domain.PlayParticipant
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayerParticipant
import mittag.rebelprincess.domain.Round
import mittag.rebelprincess.domain.RoundCard
import mittag.rebelprincess.domain.winners
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Consumer contract: who wins a Rebel Princess Play through the public [winners] seam. The
 * expected sets are hand-worked from the Rebel Princess rules: lowest average Proposals per
 * Round sat in, then most Rounds with zero or fewer Proposals, then a shared win. The Round
 * totals are valid for their Round Card (see RoundCheckTest), so they are not re-checked here.
 */
class WinnersTest {

    private val anna = PlayerParticipant(0, PlayerId("anna"))
    private val ben = PlayerParticipant(1, PlayerId("ben"))
    private val cem = PlayerParticipant(2, PlayerId("cem"))
    private val dora = PlayerParticipant(3, PlayerId("dora"))
    private val zoe = GuestParticipant(2, "zoe")

    @Test
    fun `the participant with the lowest average Proposals wins`() {
        // Anna 2 + 0 = 2 over 2 Rounds (avg 1); Ben 19 (avg 9.5); Cem 7 (avg 3.5).
        val rounds = listOf(
            Round(RoundCard.MASQUERADE_BALL, mapOf(anna to 2, ben to 10, cem to 2)),
            Round(RoundCard.MASQUERADE_BALL, mapOf(anna to 0, ben to 9, cem to 5)),
        )

        assertEquals(setOf<PlayParticipant>(anna), winners(rounds))
    }

    @Test
    fun `the lowest average wins even when another participant has the lower total`() {
        // Anna total 6 over 3 Rounds (avg 2); Dora total 3 over 1 Round (avg 3), so Anna wins on average.
        val rounds = listOf(
            Round(RoundCard.MASQUERADE_BALL, mapOf(anna to 2, ben to 6, cem to 6)),
            Round(RoundCard.MASQUERADE_BALL, mapOf(anna to 2, ben to 6, cem to 6)),
            Round(RoundCard.MASQUERADE_BALL, mapOf(anna to 2, ben to 5, cem to 5, dora to 3)),
        )

        assertEquals(setOf<PlayParticipant>(anna), winners(rounds))
    }

    @Test
    fun `a tie on average goes to the participant with more Rounds of zero or fewer Proposals`() {
        // Anna and Ben both average 3. Anna has one Round at 0, Ben none, so Anna wins the tie.
        val rounds = listOf(
            Round(RoundCard.MASQUERADE_BALL, mapOf(anna to 0, ben to 3, cem to 11)),
            Round(RoundCard.MASQUERADE_BALL, mapOf(anna to 6, ben to 3, cem to 5)),
        )

        assertEquals(setOf<PlayParticipant>(anna), winners(rounds))
    }

    @Test
    fun `a negative Round counts as zero or fewer for the tie-break`() {
        // Single Fairy sums to 5: -1 + 3 + 3. Anna and Ben both average 3 over 2 Rounds.
        // Anna has one Round at -1 (zero or fewer), Ben none, so Anna wins the tie.
        val rounds = listOf(
            Round(RoundCard.SINGLE_FAIRY, mapOf(anna to -1, ben to 3, cem to 3)),
            Round(RoundCard.MASQUERADE_BALL, mapOf(anna to 7, ben to 3, cem to 4)),
        )

        assertEquals(setOf<PlayParticipant>(anna), winners(rounds))
    }

    @Test
    fun `equal average and equal zero-or-fewer count share the win`() {
        // Anna and Ben both average 3 and each has one Round at zero or fewer, so both win.
        val rounds = listOf(
            Round(RoundCard.MASQUERADE_BALL, mapOf(anna to 0, ben to 6, cem to 8)),
            Round(RoundCard.MASQUERADE_BALL, mapOf(anna to 6, ben to 0, cem to 8)),
        )

        assertEquals(setOf<PlayParticipant>(anna, ben), winners(rounds))
    }

    @Test
    fun `a guest can win`() {
        // Zoe has 0 Proposals in her only Round, which is the lowest average, so the Guest wins.
        val rounds = listOf(
            Round(RoundCard.MASQUERADE_BALL, mapOf(zoe to 0, anna to 7, ben to 7)),
        )

        assertEquals(setOf<PlayParticipant>(zoe), winners(rounds))
    }

    @Test
    fun `no rounds means no winners`() {
        assertEquals(emptySet<PlayParticipant>(), winners(emptyList()))
    }
}
