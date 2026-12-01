package mittag.tichu.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.application.usecase.CircleFixture
import mittag.core.application.usecase.FIXED_NOW
import mittag.core.application.usecase.InMemoryPlayRepository
import mittag.core.application.api.PlayerSeat
import mittag.core.application.usecase.SequentialIdGenerator
import mittag.core.domain.Actor
import mittag.core.domain.GuestParticipant
import mittag.core.domain.PlayId
import mittag.core.domain.PlayerId
import mittag.core.domain.Player
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.SharedLoginActor
import mittag.core.vocabulary.ErrorCode
import mittag.core.vocabulary.ForbiddenException
import mittag.core.vocabulary.InvalidFieldException
import mittag.core.vocabulary.InvalidLineUpException
import mittag.core.vocabulary.NotFoundException
import mittag.tichu.application.api.AbandonTichuMatch
import mittag.tichu.application.api.AbandonTichuMatch.Result.Abandoned
import mittag.tichu.application.api.AbandonTichuMatch.Result.Discarded
import mittag.tichu.application.api.CreateTichuMatch
import mittag.tichu.application.api.DrawTichuMatch
import mittag.tichu.application.api.ReopenTichuMatch
import mittag.tichu.application.api.RecordTichuGame
import mittag.tichu.application.api.RecordTichuMatchGame
import mittag.tichu.application.api.SeatHolder
import mittag.tichu.application.api.TichuMatchProgress
import mittag.tichu.domain.MatchStatus
import mittag.tichu.domain.MatchTotals
import mittag.tichu.vocabulary.MatchStateException
import org.junit.jupiter.api.Test
import tichu.rules.TichuCall
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pure unit tests for running a Tichu Match over in-memory fakes: no Spring, no database. Each test names one rule of
 * the Match (glossary: Match, Side, Target, Guest; ADR 0005; issue #219). Expected values are worked by hand from the
 * Tichu rules, not recomputed from the code.
 */
class TichuMatchUseCasesTest {

    private val fixture = CircleFixture()
    private val circle = fixture.create(slug = "lunch-crew")
    private val anna = fixture.addPlayer("lunch-crew", fixture.owner, "Anna")
    private val ben = fixture.addPlayer("lunch-crew", fixture.owner, "Ben")
    private val cem = fixture.addPlayer("lunch-crew", fixture.owner, "Cem")
    private val dan = fixture.addPlayer("lunch-crew", fixture.owner, "Dan")
    private val eva = fixture.addPlayer("lunch-crew", fixture.owner, "Eva")
    private val plays = InMemoryPlayRepository()
    private val matches = InMemoryTichuMatchRepository()
    private val games = InMemoryTichuGameRepository()
    private val clock = StepClock(FIXED_NOW)
    private val policy = CircleAccessPolicy(fixture.admins)

    private val createUseCase = CreateTichuMatchCommand(
        fixture.circles, policy, fixture.players, plays, matches, SequentialIdGenerator("play"), clock,
    )
    private val recordUseCase = RecordTichuMatchGameCommand(
        fixture.circles, policy, fixture.players, plays, matches, games, SequentialIdGenerator("game"), clock,
    )
    private val getUseCase = GetTichuMatchCommand(fixture.circles, policy, fixture.players, plays, matches, games)
    private val abandonUseCase = AbandonTichuMatchCommand(fixture.circles, policy, fixture.players, plays, matches, games, clock)
    private val drawUseCase = DrawTichuMatchCommand(fixture.circles, policy, fixture.players, plays, matches, games, clock)
    private val reopenUseCase = ReopenTichuMatchCommand(fixture.circles, policy, fixture.players, plays, matches, games)

    @Test
    fun `a shared login creates a running match at 500 with no games, and its play is unfinished and starts now`() {
        val created = createMatch(target = 500)

        assertEquals(MatchStatus.RUNNING, created.status)
        assertEquals(500, created.target)
        assertEquals(emptyList(), created.games)
        assertEquals(MatchTotals(side0 = 0, side1 = 0), created.totals)
        assertFalse(created.isTie)
        assertEquals(FIXED_NOW, created.startedAt)
        assertEquals(FIXED_NOW, created.lastActivityAt)
        val play = plays.saved.single()
        assertEquals(created.playId, play.id)
        assertEquals("TICHU", play.gameType)
        assertNull(play.finishedAt)
        assertEquals(FIXED_NOW, play.lastActivityAt)
        assertEquals(emptyList(), games.saved)
    }

    @Test
    fun `a target that is not a multiple of 50 is refused on the target field and creates nothing`() {
        val error = assertFailsWith<InvalidFieldException> { createMatch(target = 120) }

        assertEquals("target", error.field)
        assertEquals(ErrorCode.INVALID_INPUT, error.code)
        assertEquals(emptyList(), plays.saved)
        assertEquals(emptyList(), matches.saved)
    }

    @Test
    fun `a player seated twice on creation is refused as an invalid line-up and creates nothing`() {
        assertFailsWith<InvalidLineUpException> {
            createMatch(seats = listOf(createSeat(anna), createSeat(anna), createSeat(cem), guestCreateSeat("Sam")))
        }

        assertEquals(emptyList(), plays.saved)
        assertEquals(emptyList(), matches.saved)
    }

    @Test
    fun `recording games one and two numbers them one and two and sums the totals, bumping last activity`() {
        val created = createMatch()

        recordGame(created.playId, base0 = 60, base1 = 40)
        clock.now = Instant.parse("2026-01-01T13:00:00Z")
        val second = recordGame(created.playId, base0 = 30, base1 = 70)

        assertEquals(listOf(1, 2), second.games.map { it.number })
        assertEquals(MatchTotals(side0 = 90, side1 = 110), second.totals)
        assertEquals(MatchStatus.RUNNING, second.status)
        assertEquals(Instant.parse("2026-01-01T13:00:00Z"), second.lastActivityAt)
        assertEquals(FIXED_NOW, second.startedAt)
        assertEquals(Instant.parse("2026-01-01T13:00:00Z"), plays.find(created.playId)?.lastActivityAt)
    }

    @Test
    fun `a substitute player in game two joins the play's participants at seat 4`() {
        val created = createMatch()
        recordGame(created.playId, base0 = 60, base1 = 40)

        val second = recordGame(
            created.playId,
            base0 = 30,
            base1 = 70,
            line = listOf(playerSeat(anna), playerSeat(eva), playerSeat(cem), guestSeat("Sam")),
        )

        assertEquals(eva.id, second.games[1].teams[0].seats[1].player?.id)
        assertEquals(
            listOf(
                PlayerParticipant(0, PlayerId(anna.id.value)),
                PlayerParticipant(1, PlayerId(ben.id.value)),
                PlayerParticipant(2, PlayerId(cem.id.value)),
                GuestParticipant(3, "Sam"),
                PlayerParticipant(4, PlayerId(eva.id.value)),
            ),
            plays.find(created.playId)?.participants,
        )
    }

    @Test
    fun `game one with a substitute in the fourth seat makes seats 0 to 3 its line-up and the one who did not play leaves`() {
        val created = createMatch(seats = listOf(createSeat(anna), createSeat(ben), createSeat(cem), createSeat(dan)))

        val afterGameOne = recordGame(
            created.playId,
            base0 = 60,
            base1 = 40,
            line = listOf(playerSeat(anna), playerSeat(ben), playerSeat(cem), playerSeat(eva)),
        )

        assertEquals(
            listOf(
                PlayerParticipant(0, PlayerId(anna.id.value)),
                PlayerParticipant(1, PlayerId(ben.id.value)),
                PlayerParticipant(2, PlayerId(cem.id.value)),
                PlayerParticipant(3, PlayerId(eva.id.value)),
            ),
            plays.find(created.playId)?.participants,
        )
        assertEquals(PlayerId(eva.id.value), (afterGameOne.lineUp[3] as PlayerSeat).playerId)
    }

    @Test
    fun `game one in another seat order makes seats 0 to 3 follow game one, not the start line-up`() {
        val created = createMatch(seats = listOf(createSeat(anna), createSeat(ben), createSeat(cem), createSeat(dan)))

        recordGame(
            created.playId,
            base0 = 60,
            base1 = 40,
            line = listOf(playerSeat(ben), playerSeat(anna), playerSeat(cem), playerSeat(dan)),
        )

        assertEquals(
            listOf(
                PlayerParticipant(0, PlayerId(ben.id.value)),
                PlayerParticipant(1, PlayerId(anna.id.value)),
                PlayerParticipant(2, PlayerId(cem.id.value)),
                PlayerParticipant(3, PlayerId(dan.id.value)),
            ),
            plays.find(created.playId)?.participants,
        )
    }

    @Test
    fun `a guest named like an existing guest of the play, in other case and spacing, does not join it again`() {
        val created = createMatch()
        recordGame(created.playId, base0 = 60, base1 = 40)

        val second = recordGame(
            created.playId,
            base0 = 30,
            base1 = 70,
            line = listOf(playerSeat(anna), playerSeat(ben), playerSeat(cem), guestSeat("  sam  ")),
        )

        assertEquals("Sam", second.games[1].teams[1].seats[1].guestName)
        assertEquals(4, plays.find(created.playId)?.participants?.size)
    }

    @Test
    fun `a game that brings side two past the target while side one stays under wins the match for side two`() {
        val created = createMatch(target = 500)
        recordGame(created.playId, base0 = 0, base1 = 100, smallTeam = 1)
        recordGame(created.playId, base0 = 0, base1 = 100, smallTeam = 1)

        val won = recordGame(created.playId, base0 = 0, base1 = 100, smallTeam = 1)

        assertEquals(MatchTotals(side0 = 0, side1 = 600), won.totals)
        assertEquals(MatchStatus.WON, won.status)
        assertEquals(1, won.winningSide)
        assertFalse(won.isTie)
        assertEquals(won.lastActivityAt, plays.find(created.playId)?.finishedAt)
        assertEquals(3, games.saved.size)
    }

    @Test
    fun `recording a game into a won match is refused as a match state conflict and records nothing`() {
        val created = createMatch(target = 500)
        repeat(3) { recordGame(created.playId, base0 = 0, base1 = 100, smallTeam = 1) }

        val error = assertFailsWith<MatchStateException> {
            recordGame(created.playId, base0 = 0, base1 = 100, smallTeam = 1)
        }

        assertEquals(ErrorCode.MATCH_STATE, error.code)
        assertEquals(3, games.saved.size)
    }

    @Test
    fun `equal totals at the target give the tie flag, keep the match running and leave the play unfinished`() {
        val created = createMatch(target = 500)
        recordGame(created.playId, base0 = 100, base1 = 0, smallTeam = 0)
        recordGame(created.playId, base0 = 100, base1 = 0, smallTeam = 0)
        recordGame(created.playId, base0 = 0, base1 = 100, smallTeam = 1)
        recordGame(created.playId, base0 = 0, base1 = 100, smallTeam = 1)
        recordGame(created.playId, base0 = 50, base1 = 50)

        val tied = recordGame(created.playId, base0 = 50, base1 = 50)

        assertEquals(MatchTotals(side0 = 500, side1 = 500), tied.totals)
        assertTrue(tied.isTie)
        assertEquals(MatchStatus.RUNNING, tied.status)
        assertNull(tied.winningSide)
        assertNull(plays.find(created.playId)?.finishedAt)
    }

    @Test
    fun `a standalone game's play, an unknown play and a match of another circle are not found for record and progress`() {
        val standalone = RecordTichuGameCommand(
            fixture.circles, policy, fixture.players, plays, games, SequentialIdGenerator("standalone"), clock,
        ).record(
            RecordTichuGame.Command(
                SharedLoginActor(circle.id),
                "lunch-crew",
                false,
                listOf(
                    team(60, playerSeat(anna, position = 1), playerSeat(ben, position = 3)),
                    team(40, playerSeat(cem, position = 2), guestSeat("Sam", position = 4)),
                ),
            ),
        ).playId
        val other = fixture.create(name = "Other Crew", slug = "other-crew")
        val otherMatch = createMatchIn(
            other.slug,
            SharedLoginActor(other.id),
            seats = listOf(guestCreateSeat("Ann"), guestCreateSeat("Bo"), guestCreateSeat("Cy"), guestCreateSeat("Di")),
        ).playId

        for (playId in listOf(standalone, PlayId("no-such-play"), otherMatch)) {
            assertFailsWith<NotFoundException> { recordGame(playId, base0 = 60, base1 = 40) }
            assertFailsWith<NotFoundException> { getUseCase.progress(SharedLoginActor(circle.id), "lunch-crew", playId) }
        }
    }

    @Test
    fun `abandoning a match with no games discards it, so its play is gone and it is not found afterwards`() {
        val created = createMatch()

        val result = abandonUseCase.abandon(SharedLoginActor(circle.id), "lunch-crew", created.playId)

        assertEquals(Discarded, result)
        assertNull(plays.find(created.playId))
        assertNull(matches.find(created.playId))
        assertEquals(emptyList(), plays.findRunning(circle.id))
        assertFailsWith<NotFoundException> {
            getUseCase.progress(SharedLoginActor(circle.id), "lunch-crew", created.playId)
        }
    }

    @Test
    fun `abandoning a running match ends its play at the clock and keeps its last activity`() {
        val created = createMatch()
        clock.now = Instant.parse("2026-01-01T13:00:00Z")
        recordGame(created.playId, base0 = 60, base1 = 40)
        clock.now = Instant.parse("2026-01-01T14:00:00Z")

        val abandoned = (abandonUseCase.abandon(SharedLoginActor(circle.id), "lunch-crew", created.playId) as Abandoned).progress

        assertEquals(MatchStatus.ABANDONED, abandoned.status)
        assertNull(abandoned.winningSide)
        assertEquals(Instant.parse("2026-01-01T13:00:00Z"), abandoned.lastActivityAt)
        val play = plays.find(created.playId)
        assertEquals(Instant.parse("2026-01-01T14:00:00Z"), play?.finishedAt)
        assertEquals(Instant.parse("2026-01-01T13:00:00Z"), play?.lastActivityAt)
    }

    @Test
    fun `abandoning a match that is already abandoned is refused as a match state conflict`() {
        val created = createMatch()
        recordGame(created.playId, base0 = 60, base1 = 40)
        abandonUseCase.abandon(SharedLoginActor(circle.id), "lunch-crew", created.playId)

        val error = assertFailsWith<MatchStateException> {
            abandonUseCase.abandon(SharedLoginActor(circle.id), "lunch-crew", created.playId)
        }

        assertEquals(ErrorCode.MATCH_STATE, error.code)
    }

    @Test
    fun `drawing a match on a 500 to 500 tie ends it as a draw at the clock and keeps its last activity`() {
        val created = createMatch(target = 500)
        recordTieAt500(created.playId)
        clock.now = Instant.parse("2026-01-01T15:00:00Z")

        val drawn = drawUseCase.draw(SharedLoginActor(circle.id), "lunch-crew", created.playId)

        assertEquals(MatchStatus.DRAW, drawn.status)
        assertNull(drawn.winningSide)
        assertEquals(MatchTotals(side0 = 500, side1 = 500), drawn.totals)
        assertEquals(FIXED_NOW, drawn.lastActivityAt)
        val play = plays.find(created.playId)
        assertEquals(Instant.parse("2026-01-01T15:00:00Z"), play?.finishedAt)
        assertEquals(FIXED_NOW, play?.lastActivityAt)
    }

    @Test
    fun `drawing a match that has no tie is refused as a match state conflict and finishes nothing`() {
        val created = createMatch()
        recordGame(created.playId, base0 = 60, base1 = 40)

        val error = assertFailsWith<MatchStateException> {
            drawUseCase.draw(SharedLoginActor(circle.id), "lunch-crew", created.playId)
        }

        assertEquals(ErrorCode.MATCH_STATE, error.code)
        assertNull(plays.find(created.playId)?.finishedAt)
    }

    @Test
    fun `drawing a won match is refused as a match state conflict and leaves the match won`() {
        val created = createMatch(target = 500)
        repeat(3) { recordGame(created.playId, base0 = 0, base1 = 100, smallTeam = 1) }

        val error = assertFailsWith<MatchStateException> {
            drawUseCase.draw(SharedLoginActor(circle.id), "lunch-crew", created.playId)
        }

        assertEquals(ErrorCode.MATCH_STATE, error.code)
        assertEquals(MatchStatus.WON, matches.find(created.playId)?.status)
    }

    @Test
    fun `reopening a won match as the owner returns it to running with its games and totals and no finish`() {
        val created = createMatch(target = 500)
        repeat(3) { recordGame(created.playId, base0 = 0, base1 = 100, smallTeam = 1) }
        clock.now = Instant.parse("2026-01-01T15:00:00Z")

        val reopened = reopenUseCase.reopen(fixture.owner, "lunch-crew", created.playId)

        assertEquals(MatchStatus.RUNNING, reopened.status)
        assertNull(reopened.winningSide)
        assertEquals(3, reopened.games.size)
        assertEquals(MatchTotals(side0 = 0, side1 = 600), reopened.totals)
        assertNull(plays.find(created.playId)?.finishedAt)
    }

    @Test
    fun `recording a game into a reopened won match wins it again for the same side while the totals still pass the target`() {
        val created = createMatch(target = 500)
        repeat(3) { recordGame(created.playId, base0 = 0, base1 = 100, smallTeam = 1) }
        reopenUseCase.reopen(fixture.owner, "lunch-crew", created.playId)

        val next = recordGame(created.playId, base0 = 0, base1 = 100, smallTeam = 1)

        assertEquals(MatchStatus.WON, next.status)
        assertEquals(1, next.winningSide)
        assertEquals(MatchTotals(side0 = 0, side1 = 800), next.totals)
        assertEquals(4, next.games.size)
    }

    @Test
    fun `reopening a won match as a shared login is refused as forbidden and leaves the match won`() {
        val created = createMatch(target = 500)
        repeat(3) { recordGame(created.playId, base0 = 0, base1 = 100, smallTeam = 1) }

        assertFailsWith<ForbiddenException> {
            reopenUseCase.reopen(SharedLoginActor(circle.id), "lunch-crew", created.playId)
        }

        assertEquals(MatchStatus.WON, matches.find(created.playId)?.status)
    }

    @Test
    fun `reopening a running match as the owner is refused as a match state conflict`() {
        val created = createMatch()

        val error = assertFailsWith<MatchStateException> {
            reopenUseCase.reopen(fixture.owner, "lunch-crew", created.playId)
        }

        assertEquals(ErrorCode.MATCH_STATE, error.code)
    }

    /** Records the six Games that bring a Match with Target 500 to 500:500 with the Match still running. */
    private fun recordTieAt500(playId: PlayId) {
        recordGame(playId, base0 = 100, base1 = 0, smallTeam = 0)
        recordGame(playId, base0 = 100, base1 = 0, smallTeam = 0)
        recordGame(playId, base0 = 0, base1 = 100, smallTeam = 1)
        recordGame(playId, base0 = 0, base1 = 100, smallTeam = 1)
        recordGame(playId, base0 = 50, base1 = 50)
        recordGame(playId, base0 = 50, base1 = 50)
    }

    /** Creates a Match at [target] in the Circle "lunch-crew" with the line-up Anna, Ben, Cem and the Guest Sam. */
    private fun createMatch(
        target: Int = 500,
        seats: List<SeatHolder> = listOf(createSeat(anna), createSeat(ben), createSeat(cem), guestCreateSeat("Sam")),
    ): TichuMatchProgress = createMatchIn("lunch-crew", SharedLoginActor(circle.id), target, seats)

    private fun createMatchIn(
        slug: String,
        actor: Actor,
        target: Int = 500,
        seats: List<SeatHolder> = listOf(createSeat(anna), createSeat(ben), createSeat(cem), guestCreateSeat("Sam")),
    ): TichuMatchProgress = createUseCase.create(CreateTichuMatch.Command(actor, slug, target, seats))

    /**
     * Records one Game of a Match with the default line-up of Anna and Ben against Cem and Sam, or [line] when given.
     * Team 0 is seats 0 and 1, team 1 seats 2 and 3. [smallTeam] is the team whose first finisher made a Small Tichu;
     * that team finishes first and third, the other second and fourth. Without it the finishes are 1, 3 for team 0 and
     * 2, 4 for team 1.
     */
    private fun recordGame(
        playId: PlayId,
        base0: Int,
        base1: Int,
        smallTeam: Int? = null,
        line: List<RecordTichuGame.Seat> = listOf(playerSeat(anna), playerSeat(ben), playerSeat(cem), guestSeat("Sam")),
    ): TichuMatchProgress {
        val positions = if (smallTeam == 1) listOf(2, 4, 1, 3) else listOf(1, 3, 2, 4)
        val calls = List(4) { index ->
            val smallSeat = if (smallTeam == 0) 0 else if (smallTeam == 1) 2 else -1
            if (index == smallSeat) TichuCall.SMALL else TichuCall.NONE
        }
        val seats = line.mapIndexed { index, seat ->
            RecordTichuGame.Seat(seat.holder, positions[index], calls[index], 0)
        }
        return recordUseCase.record(
            RecordTichuMatchGame.Command(
                SharedLoginActor(circle.id),
                "lunch-crew",
                playId,
                false,
                listOf(RecordTichuGame.Team(base0, seats.subList(0, 2)), RecordTichuGame.Team(base1, seats.subList(2, 4))),
            ),
        )
    }

    private fun playerSeat(player: Player, position: Int? = null) =
        RecordTichuGame.Seat(SeatHolder(player.id.value, null), position, TichuCall.NONE, 0)

    private fun createSeat(player: Player) = SeatHolder(player.id.value, null)

    private fun guestCreateSeat(name: String) = SeatHolder(null, name)

    private fun guestSeat(name: String, position: Int? = null) =
        RecordTichuGame.Seat(SeatHolder(null, name), position, TichuCall.NONE, 0)

    private fun team(baseScore: Int, first: RecordTichuGame.Seat, second: RecordTichuGame.Seat) =
        RecordTichuGame.Team(baseScore, listOf(first, second))
}

/** A clock the test moves by hand, so a Game's time and the Play's last activity can be told apart. */
private class StepClock(var now: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): Clock = this
    override fun instant(): Instant = now
}
