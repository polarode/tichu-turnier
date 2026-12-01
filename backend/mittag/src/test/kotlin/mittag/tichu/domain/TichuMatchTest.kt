package mittag.tichu.domain

import mittag.core.domain.PlayId
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayerOccupant
import mittag.core.vocabulary.ErrorCode
import mittag.tichu.vocabulary.MatchStateException
import org.junit.jupiter.api.Test
import tichu.rules.TichuCall
import tichu.rules.score
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pure unit tests for the Tichu Match over plain values: no Spring, no database. Each test names one rule of the
 * Match (glossary: Match, Side, Target; ADR 0005). Expected values are worked by hand from the Tichu rules, not
 * recomputed from the code.
 */
class TichuMatchTest {

    private val playId = PlayId("play-1")

    private fun running(target: Int = 500) = TichuMatch(playId, target, MatchStatus.RUNNING, null)

    private fun seat(seat: Int, position: Int) =
        TichuSeat(seat, PlayerOccupant(PlayerId("player-$seat")), position, TichuCall.NONE, 0)

    /** A Game with the given base scores and no calls; seats 0 and 2 finish 1st and 3rd, seats 1 and 3 2nd and 4th. */
    private fun game(number: Int, base0: Int, base1: Int) = TichuGame(
        id = TichuGameId("game-$number"),
        playId = playId,
        number = number,
        recordedAt = Instant.parse("2026-02-01T18:00:00Z"),
        beschiss = false,
        teams = listOf(
            TichuTeam(base0, listOf(seat(0, 1), seat(1, 3))),
            TichuTeam(base1, listOf(seat(2, 2), seat(3, 4))),
        ),
    )

    @Test
    fun `the totals of two games add each side's scores`() {
        val totals = matchTotals(listOf(game(1, 100, 0), game(2, 30, 70)).map { score(it.toFacts()) })

        assertEquals(MatchTotals(130, 70), totals)
    }

    @Test
    fun `a game that brings one side past the target while the other stays under wins for that side`() {
        val after = running(target = 500).afterGame(MatchTotals(480, 520))

        assertEquals(TichuMatch(playId, 500, MatchStatus.WON, 1), after)
    }

    @Test
    fun `when both sides are past the target the higher total wins`() {
        val after = running(target = 500).afterGame(MatchTotals(600, 550))

        assertEquals(TichuMatch(playId, 500, MatchStatus.WON, 0), after)
    }

    @Test
    fun `equal totals at the target stay running and count as a tie`() {
        val match = running(target = 500)

        val after = match.afterGame(MatchTotals(500, 500))

        assertEquals(MatchStatus.RUNNING, after.status)
        assertNull(after.winningSide)
        assertTrue(match.isTie(MatchTotals(500, 500)))
    }

    @Test
    fun `equal totals below the target are not a tie`() {
        assertFalse(running(target = 500).isTie(MatchTotals(300, 300)))
    }

    @Test
    fun `abandoning a running match ends it as abandoned`() {
        assertEquals(TichuMatch(playId, 500, MatchStatus.ABANDONED, null), running().abandon())
    }

    @Test
    fun `abandoning a won match is a match state conflict`() {
        val won = TichuMatch(playId, 500, MatchStatus.WON, 1)

        val error = assertFailsWith<MatchStateException> { won.abandon() }

        assertEquals(ErrorCode.MATCH_STATE, error.code)
    }

    @Test
    fun `drawing a tied match ends it as a draw`() {
        assertEquals(
            TichuMatch(playId, 500, MatchStatus.DRAW, null),
            running(target = 500).draw(MatchTotals(500, 500)),
        )
    }

    @Test
    fun `drawing a match without a tie is a match state conflict`() {
        val error = assertFailsWith<MatchStateException> { running(target = 500).draw(MatchTotals(300, 300)) }

        assertEquals(ErrorCode.MATCH_STATE, error.code)
    }

    @Test
    fun `reopening a won match returns it to running without a winner`() {
        val won = TichuMatch(playId, 500, MatchStatus.WON, 1)

        assertEquals(TichuMatch(playId, 500, MatchStatus.RUNNING, null), won.reopen())
    }

    @Test
    fun `reopening a running match is a match state conflict`() {
        val error = assertFailsWith<MatchStateException> { running().reopen() }

        assertEquals(ErrorCode.MATCH_STATE, error.code)
    }

    @Test
    fun `recording a game into a finished match is a match state conflict`() {
        val won = TichuMatch(playId, 500, MatchStatus.WON, 1)

        val error = assertFailsWith<MatchStateException> { won.afterGame(MatchTotals(480, 520)) }

        assertEquals(ErrorCode.MATCH_STATE, error.code)
    }

    @Test
    fun `a target is valid when it is a multiple of 50 from 100 to 10000`() {
        assertTrue(isValidTarget(100))
        assertTrue(isValidTarget(500))
        assertTrue(isValidTarget(1000))
        assertTrue(isValidTarget(10000))
    }

    @Test
    fun `a target that is not a multiple of 50 or is out of range is invalid`() {
        assertFalse(isValidTarget(50))
        assertFalse(isValidTarget(120))
        assertFalse(isValidTarget(10050))
    }
}
