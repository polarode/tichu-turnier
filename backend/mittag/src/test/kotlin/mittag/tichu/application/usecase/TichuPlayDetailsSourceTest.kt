package mittag.tichu.application.usecase

import mittag.core.domain.PlayId
import mittag.tichu.domain.GuestOccupant
import mittag.tichu.domain.MatchTotals
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuGameId
import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.MatchStatus
import mittag.tichu.domain.MatchTichuPlayDetails
import mittag.tichu.domain.StandaloneTichuPlayDetails
import mittag.tichu.domain.TichuMatch
import mittag.tichu.domain.TichuMatchRepository
import mittag.tichu.domain.TichuPlayKind
import mittag.tichu.domain.TichuSeat
import mittag.tichu.domain.TichuSeatDetails
import mittag.tichu.domain.TichuTeam
import mittag.tichu.domain.TichuTeamDetails
import org.junit.jupiter.api.Test
import tichu.rules.TichuCall
import tichu.rules.TichuRuleViolation
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Pure unit tests for the Tichu details of recent Plays over in-memory fakes: no Spring, no database. The expected
 * Game Scores and the double win are the outcomes tichu-core's ScoringTest states for the same facts, not recomputed
 * here (issue #216, #218).
 */
class TichuPlayDetailsSourceTest {

    private val games = InMemoryTichuGameRepository()
    private val matches = InMemoryTichuMatchRepository()
    private val source = TichuPlayDetailsSource(games, matches)

    @Test
    fun `a successful small tichu scores its team 100 more than its base score`() {
        games.save(game("play-1", beschiss = false, base0 = 60, base1 = 40, seats = listOf(
            seatOf(0, 1, TichuCall.SMALL), seatOf(1, 4), seatOf(2, 2), seatOf(3, 3),
        )))

        val details = source.detailsOf(listOf(PlayId("play-1")))

        assertEquals(
            StandaloneTichuPlayDetails(
                beschiss = false,
                doubleWin = false,
                teams = listOf(TichuTeamDetails(60, 160), TichuTeamDetails(40, 40)),
                seats = listOf(
                    TichuSeatDetails(0, 1, TichuCall.SMALL, 0),
                    TichuSeatDetails(1, 4, TichuCall.NONE, 0),
                    TichuSeatDetails(2, 2, TichuCall.NONE, 0),
                    TichuSeatDetails(3, 3, TichuCall.NONE, 0),
                ),
            ),
            details[PlayId("play-1")],
        )
    }

    @Test
    fun `a double win scores 200 for the winners and 0 for the losers, with base scores 0 and 0`() {
        games.save(game("play-1", beschiss = false, base0 = 0, base1 = 0, seats = listOf(
            seatOf(0, 1), seatOf(1, 2), seatOf(2, null), seatOf(3, null),
        )))

        val details = source.detailsOf(listOf(PlayId("play-1")))

        assertEquals(
            StandaloneTichuPlayDetails(
                beschiss = false,
                doubleWin = true,
                teams = listOf(TichuTeamDetails(0, 200), TichuTeamDetails(0, 0)),
                seats = listOf(
                    TichuSeatDetails(0, 1, TichuCall.NONE, 0),
                    TichuSeatDetails(1, 2, TichuCall.NONE, 0),
                    TichuSeatDetails(2, null, TichuCall.NONE, 0),
                    TichuSeatDetails(3, null, TichuCall.NONE, 0),
                ),
            ),
            details[PlayId("play-1")],
        )
    }

    @Test
    fun `a failed grand tichu costs its team 200 from its base score`() {
        games.save(game("play-1", beschiss = false, base0 = 60, base1 = 40, seats = listOf(
            seatOf(0, 1), seatOf(1, 3), seatOf(2, 4, TichuCall.GRAND), seatOf(3, 2),
        )))

        val details = source.detailsOf(listOf(PlayId("play-1")))

        assertEquals(
            StandaloneTichuPlayDetails(
                beschiss = false,
                doubleWin = false,
                teams = listOf(TichuTeamDetails(60, 60), TichuTeamDetails(40, -160)),
                seats = listOf(
                    TichuSeatDetails(0, 1, TichuCall.NONE, 0),
                    TichuSeatDetails(1, 3, TichuCall.NONE, 0),
                    TichuSeatDetails(2, 4, TichuCall.GRAND, 0),
                    TichuSeatDetails(3, 2, TichuCall.NONE, 0),
                ),
            ),
            details[PlayId("play-1")],
        )
    }

    @Test
    fun `the seats carry the position, call and bombs stored for each seat`() {
        games.save(game("play-1", beschiss = false, base0 = 60, base1 = 40, seats = listOf(
            seatOf(0, 3, TichuCall.NONE, 1), seatOf(1, 1, TichuCall.SMALL, 2), seatOf(2, 2, TichuCall.NONE, 0), seatOf(3, 4, TichuCall.NONE, 3),
        )))

        val seats = (source.detailsOf(listOf(PlayId("play-1")))[PlayId("play-1")] as StandaloneTichuPlayDetails).seats

        assertEquals(
            listOf(
                TichuSeatDetails(0, 3, TichuCall.NONE, 1),
                TichuSeatDetails(1, 1, TichuCall.SMALL, 2),
                TichuSeatDetails(2, 2, TichuCall.NONE, 0),
                TichuSeatDetails(3, 4, TichuCall.NONE, 3),
            ),
            seats,
        )
    }

    @Test
    fun `the beschiss flag is carried into the details`() {
        games.save(game("play-1", beschiss = true, base0 = 60, base1 = 40, seats = listOf(
            seatOf(0, 1, TichuCall.SMALL), seatOf(1, 4), seatOf(2, 2), seatOf(3, 3),
        )))

        val details = source.detailsOf(listOf(PlayId("play-1")))

        assertEquals(true, (details.getValue(PlayId("play-1")) as StandaloneTichuPlayDetails).beschiss)
    }

    @Test
    fun `a batch of two plays is answered in one read of the games`() {
        games.save(game("play-1", beschiss = false, base0 = 60, base1 = 40, seats = listOf(
            seatOf(0, 1, TichuCall.SMALL), seatOf(1, 4), seatOf(2, 2), seatOf(3, 3),
        )))
        games.save(game("play-2", beschiss = false, base0 = 0, base1 = 0, seats = listOf(
            seatOf(0, 1), seatOf(1, 2), seatOf(2, null), seatOf(3, null),
        )))
        val counting = CountingGames(games)

        val details = TichuPlayDetailsSource(counting, matches).detailsOf(listOf(PlayId("play-1"), PlayId("play-2")))

        assertEquals(1, counting.batchReads)
        assertEquals(
            StandaloneTichuPlayDetails(
                beschiss = false,
                doubleWin = false,
                teams = listOf(TichuTeamDetails(60, 160), TichuTeamDetails(40, 40)),
                seats = listOf(
                    TichuSeatDetails(0, 1, TichuCall.SMALL, 0),
                    TichuSeatDetails(1, 4, TichuCall.NONE, 0),
                    TichuSeatDetails(2, 2, TichuCall.NONE, 0),
                    TichuSeatDetails(3, 3, TichuCall.NONE, 0),
                ),
            ),
            details[PlayId("play-1")],
        )
        assertEquals(
            StandaloneTichuPlayDetails(
                beschiss = false,
                doubleWin = true,
                teams = listOf(TichuTeamDetails(0, 200), TichuTeamDetails(0, 0)),
                seats = listOf(
                    TichuSeatDetails(0, 1, TichuCall.NONE, 0),
                    TichuSeatDetails(1, 2, TichuCall.NONE, 0),
                    TichuSeatDetails(2, null, TichuCall.NONE, 0),
                    TichuSeatDetails(3, null, TichuCall.NONE, 0),
                ),
            ),
            details[PlayId("play-2")],
        )
    }

    @Test
    fun `a standalone game is marked as one and carries no match fields`() {
        games.save(game("play-1", beschiss = false, base0 = 60, base1 = 40, seats = listOf(
            seatOf(0, 1, TichuCall.SMALL), seatOf(1, 4), seatOf(2, 2), seatOf(3, 3),
        )))

        val details = source.detailsOf(listOf(PlayId("play-1"))).getValue(PlayId("play-1"))

        assertEquals(TichuPlayKind.STANDALONE, (details as StandaloneTichuPlayDetails).kind)
    }

    @Test
    fun `a match with two games shows its literal totals and game count`() {
        matches.save(TichuMatch(PlayId("match-1"), 500, MatchStatus.RUNNING, winningSide = null))
        val first = game("match-1", beschiss = false, base0 = 100, base1 = 0, seats = listOf(
            seatOf(0, 1), seatOf(1, 4), seatOf(2, 2), seatOf(3, 3),
        ))
        games.save(first)
        games.save(first.copy(id = TichuGameId("game-match-1-2"), number = 2))

        val details = source.detailsOf(listOf(PlayId("match-1"))).getValue(PlayId("match-1"))

        assertEquals(
            MatchTichuPlayDetails(
                target = 500,
                status = MatchStatus.RUNNING,
                winningSide = null,
                totals = MatchTotals(side0 = 200, side1 = 0),
                gameCount = 2,
            ),
            details,
        )
        assertEquals(TichuPlayKind.MATCH, (details as MatchTichuPlayDetails).kind)
    }

    @Test
    fun `a running match with no games shows totals of zero to zero`() {
        matches.save(TichuMatch(PlayId("match-0"), 500, MatchStatus.RUNNING, winningSide = null))

        val details = source.detailsOf(listOf(PlayId("match-0"))).getValue(PlayId("match-0"))

        assertEquals(
            MatchTichuPlayDetails(target = 500, status = MatchStatus.RUNNING, winningSide = null, totals = MatchTotals(side0 = 0, side1 = 0), gameCount = 0),
            details,
        )
    }

    @Test
    fun `a play without a tichu game is an invariant breach that names the play`() {
        val error = assertFailsWith<IllegalStateException> {
            source.detailsOf(listOf(PlayId("play-9")))
        }

        assertTrue(error.message!!.contains("play-9"), "message names the play: ${error.message}")
    }

    @Test
    fun `a stored game with a team of one seat is an invariant breach that names the play`() {
        games.save(
            TichuGame(
                id = TichuGameId("game-4"),
                playId = PlayId("play-4"),
                number = 1,
                recordedAt = Instant.parse("2026-02-01T18:00:00Z"),
                beschiss = false,
                teams = listOf(TichuTeam(60, listOf(seatOf(0, 1))), TichuTeam(40, listOf(seatOf(2, 2), seatOf(3, 3)))),
            ),
        )

        val error = assertFailsWith<IllegalStateException> {
            source.detailsOf(listOf(PlayId("play-4")))
        }

        assertTrue(error.message!!.contains("play-4"), "message names the play: ${error.message}")
    }

    @Test
    fun `stored facts that tichu-core refuses are an invariant breach that names the play and keeps the cause`() {
        games.save(game("play-3", beschiss = false, base0 = 60, base1 = 30, seats = listOf(
            seatOf(0, 1), seatOf(1, 4), seatOf(2, 2), seatOf(3, 3),
        )))

        val error = assertFailsWith<IllegalStateException> {
            source.detailsOf(listOf(PlayId("play-3")))
        }

        assertTrue(error.message!!.contains("play-3"), "message names the play: ${error.message}")
        assertIs<TichuRuleViolation>(error.cause)
    }

    private fun game(playId: String, beschiss: Boolean, base0: Int, base1: Int, seats: List<TichuSeat>): TichuGame =
        TichuGame(
            id = TichuGameId("game-$playId"),
            playId = PlayId(playId),
            number = 1,
            recordedAt = Instant.parse("2026-02-01T18:00:00Z"),
            beschiss = beschiss,
            teams = listOf(TichuTeam(base0, seats.subList(0, 2)), TichuTeam(base1, seats.subList(2, 4))),
        )

    private fun seatOf(seat: Int, position: Int?, call: TichuCall = TichuCall.NONE, bombs: Int = 0) =
        TichuSeat(seat, GuestOccupant("Seat $seat"), position, call, bombs)

    /** Counts the batch reads of the games port and otherwise answers from the in-memory fake. */
    private class CountingGames(private val delegate: InMemoryTichuGameRepository) : TichuGameRepository {
        var batchReads = 0
            private set

        override fun save(game: TichuGame): TichuGame = delegate.save(game)

        override fun findByPlayIds(playIds: Collection<PlayId>): List<TichuGame> {
            batchReads++
            return delegate.findByPlayIds(playIds)
        }
    }
}
