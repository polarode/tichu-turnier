package mittag.rebelprincess.application.usecase

import mittag.core.application.api.PlayerSeat
import mittag.core.application.api.SeatHolder
import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.application.usecase.CircleFixture
import mittag.core.application.usecase.FIXED_NOW
import mittag.core.application.usecase.InMemoryPlayRepository
import mittag.core.application.usecase.SequentialIdGenerator
import mittag.core.domain.Actor
import mittag.core.domain.PlayId
import mittag.core.domain.Player
import mittag.core.domain.SharedLoginActor
import mittag.core.vocabulary.ForbiddenException
import mittag.core.vocabulary.PlayStateException
import mittag.rebelprincess.application.api.DiscardRebelPrincessPlay
import mittag.rebelprincess.application.api.FinishRebelPrincessPlay
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.application.api.RecordRebelPrincessRound
import mittag.rebelprincess.application.api.ReopenRebelPrincessPlay
import mittag.rebelprincess.application.api.StartRebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayStatus
import mittag.rebelprincess.domain.RoundCard
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pure unit tests for finishing, discarding and reopening a Rebel Princess Play over in-memory fakes. Each test names one
 * rule of the Play's end (glossary: Rebel Princess Play; ADR 0005 for the Match pattern these copy). Expected values are
 * worked by hand: a Masquerade Ball Round has 14 Proposals with 3 players.
 */
class FinishDiscardReopenRebelPrincessPlayUseCasesTest {

    private val fixture = CircleFixture()
    private val circle = fixture.create(slug = "lunch-crew")
    private val anna = fixture.addPlayer("lunch-crew", fixture.owner, "Anna")
    private val ben = fixture.addPlayer("lunch-crew", fixture.owner, "Ben")
    private val cem = fixture.addPlayer("lunch-crew", fixture.owner, "Cem")
    private val plays = InMemoryPlayRepository()
    private val rebelPrincessPlays = InMemoryRebelPrincessPlayRepository()
    private val clock = StepClock(FIXED_NOW)
    private val policy = CircleAccessPolicy(fixture.admins)
    private val sharedLogin = SharedLoginActor(circle.id)

    private val startUseCase = StartRebelPrincessPlayCommand(
        fixture.circles, policy, fixture.players, plays, rebelPrincessPlays, SequentialIdGenerator("play"), clock,
    )
    private val recordUseCase = RecordRebelPrincessRoundCommand(
        fixture.circles, policy, fixture.players, plays, rebelPrincessPlays, clock,
    )
    private val finishUseCase = FinishRebelPrincessPlayCommand(
        fixture.circles, policy, fixture.players, plays, rebelPrincessPlays, clock,
    )
    private val discardUseCase = DiscardRebelPrincessPlayCommand(
        fixture.circles, policy, fixture.players, plays, rebelPrincessPlays, clock,
    )
    private val reopenUseCase = ReopenRebelPrincessPlayCommand(
        fixture.circles, policy, fixture.players, plays, rebelPrincessPlays,
    )

    @Test
    fun `finishing a play with no round is refused as a play state conflict`() {
        val playId = startPlay()

        assertFailsWith<PlayStateException> { finish(playId) }

        assertEquals(RebelPrincessPlayStatus.RUNNING, rebelPrincessPlays.saved.single().status)
    }

    @Test
    fun `finishing after two rounds makes the lowest average the winner, stamps the finish and keeps the last activity`() {
        val playId = startPlay()
        val firstRoundAt = Instant.parse("2026-01-01T13:00:00Z")
        val secondRoundAt = Instant.parse("2026-01-01T13:30:00Z")
        val finishedAt = Instant.parse("2026-01-01T14:00:00Z")
        clock.now = firstRoundAt
        record(playId, listOf(seat(anna, 1), seat(ben, 13), seat(cem, 0)))
        clock.now = secondRoundAt
        record(playId, listOf(seat(anna, 1), seat(ben, 6), seat(cem, 7)))
        clock.now = finishedAt

        val finished = finish(playId)

        assertEquals(RebelPrincessPlayStatus.FINISHED, finished.status)
        assertEquals(listOf(0), finished.winners.map { it.seat })
        assertEquals(finishedAt, finished.finishedAt)
        assertEquals(secondRoundAt, finished.lastActivityAt)
        assertEquals(finishedAt, plays.saved.single().finishedAt)
        assertEquals(secondRoundAt, plays.saved.single().lastActivityAt)
    }

    @Test
    fun `recording a round into a finished play is refused as a play state conflict`() {
        val playId = startPlay()
        record(playId, listOf(seat(anna, 1), seat(ben, 13), seat(cem, 0)))
        finish(playId)

        assertFailsWith<PlayStateException> {
            record(playId, listOf(seat(anna, 1), seat(ben, 6), seat(cem, 7)))
        }
    }

    @Test
    fun `discarding a play with no round deletes it from the play index and its Rebel Princess part`() {
        val playId = startPlay()

        val result = discard(playId)

        assertEquals(DiscardRebelPrincessPlay.Result.Discarded, result)
        assertNull(plays.find(playId))
        assertNull(rebelPrincessPlays.find(playId))
    }

    @Test
    fun `discarding a play with rounds abandons it, stamps the finish and names no winner`() {
        val playId = startPlay()
        record(playId, listOf(seat(anna, 1), seat(ben, 13), seat(cem, 0)))
        val abandonedAt = Instant.parse("2026-01-01T14:00:00Z")
        clock.now = abandonedAt

        val result = discard(playId)

        val abandoned = (result as DiscardRebelPrincessPlay.Result.Abandoned).progress
        assertEquals(RebelPrincessPlayStatus.ABANDONED, abandoned.status)
        assertEquals(abandonedAt, abandoned.finishedAt)
        assertTrue(abandoned.winners.isEmpty())
        assertEquals(RebelPrincessPlayStatus.ABANDONED, rebelPrincessPlays.saved.single().status)
    }

    @Test
    fun `reopening by a shared login is refused as forbidden, since only the owner reopens`() {
        val playId = startPlay()
        record(playId, listOf(seat(anna, 1), seat(ben, 13), seat(cem, 0)))
        finish(playId)

        assertFailsWith<ForbiddenException> { reopen(sharedLogin, playId) }

        assertEquals(RebelPrincessPlayStatus.FINISHED, rebelPrincessPlays.saved.single().status)
    }

    @Test
    fun `reopening a running play is refused as a play state conflict`() {
        val playId = startPlay()
        record(playId, listOf(seat(anna, 1), seat(ben, 13), seat(cem, 0)))

        assertFailsWith<PlayStateException> { reopen(fixture.owner, playId) }
    }

    @Test
    fun `reopening a finished play by the owner runs it again, clears its finish and keeps its rounds`() {
        val playId = startPlay()
        record(playId, listOf(seat(anna, 1), seat(ben, 13), seat(cem, 0)))
        finish(playId)

        val reopened = reopen(fixture.owner, playId)

        assertEquals(RebelPrincessPlayStatus.RUNNING, reopened.status)
        assertNull(reopened.finishedAt)
        assertNull(plays.saved.single().finishedAt)
        assertEquals(listOf(1), reopened.rounds.map { it.number })
        assertEquals(listOf(0, 1, 2), reopened.participants.map { it.seat })
        assertTrue(reopened.winners.isEmpty())
    }

    private fun startPlay(): PlayId = startUseCase.start(
        StartRebelPrincessPlay.Command(
            sharedLogin,
            "lunch-crew",
            listOf(SeatHolder(anna.id.value, null), SeatHolder(ben.id.value, null), SeatHolder(cem.id.value, null)),
        ),
    ).playId

    private fun record(playId: PlayId, seats: List<RecordRebelPrincessRound.Seat>): RebelPrincessPlayProgress =
        recordUseCase.record(
            RecordRebelPrincessRound.Command(sharedLogin, "lunch-crew", playId, RoundCard.MASQUERADE_BALL, false, seats),
        )

    private fun finish(playId: PlayId): RebelPrincessPlayProgress =
        finishUseCase.finish(sharedLogin, "lunch-crew", playId)

    private fun discard(playId: PlayId): DiscardRebelPrincessPlay.Result =
        discardUseCase.discard(sharedLogin, "lunch-crew", playId)

    private fun reopen(actor: Actor, playId: PlayId): RebelPrincessPlayProgress =
        reopenUseCase.reopen(actor, "lunch-crew", playId)

    private fun seat(player: Player, proposals: Int) =
        RecordRebelPrincessRound.Seat(SeatHolder(player.id.value, null), proposals, null)
}
