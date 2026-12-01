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
import mittag.core.vocabulary.ErrorCode
import mittag.core.vocabulary.InvalidFieldException
import mittag.core.vocabulary.InvalidLineUpException
import mittag.core.vocabulary.NotFoundException
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.application.api.StartRebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayStatus
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pure unit tests for starting and reading a Rebel Princess Play over in-memory fakes: no Spring, no database. Each test
 * names one rule of the Play (glossary: Rebel Princess Play, Round; ADR 0005 and 0006 for the Match pattern it copies).
 */
class RebelPrincessPlayUseCasesTest {

    private val fixture = CircleFixture()
    private val circle = fixture.create(slug = "lunch-crew")
    private val anna = fixture.addPlayer("lunch-crew", fixture.owner, "Anna")
    private val ben = fixture.addPlayer("lunch-crew", fixture.owner, "Ben")
    private val cem = fixture.addPlayer("lunch-crew", fixture.owner, "Cem")
    private val plays = InMemoryPlayRepository()
    private val rebelPrincessPlays = InMemoryRebelPrincessPlayRepository()
    private val clock = StepClock(FIXED_NOW)
    private val policy = CircleAccessPolicy(fixture.admins)

    private val startUseCase = StartRebelPrincessPlayCommand(
        fixture.circles, policy, fixture.players, plays, rebelPrincessPlays, SequentialIdGenerator("play"), clock,
    )
    private val getUseCase = GetRebelPrincessPlayCommand(fixture.circles, policy, fixture.players, plays, rebelPrincessPlays)

    @Test
    fun `a shared login starts a running play of three seats with no rounds, seats 0 to 2 and no averages`() {
        val started = start(listOf(seat(anna), seat(ben), guestSeat("Sam")))

        assertEquals(RebelPrincessPlayStatus.RUNNING, started.status)
        assertEquals(listOf(0, 1, 2), started.participants.map { it.seat })
        assertEquals(listOf("Anna", "Ben", null), started.participants.map { (it as? PlayerSeat)?.name })
        assertEquals(listOf(0, 1, 2), started.totals.map { it.seat })
        assertTrue(started.totals.all { it.total == 0 && it.average == null })
        assertTrue(started.winners.isEmpty())
        assertEquals(null, started.finishedAt)
        assertEquals(FIXED_NOW, started.startedAt)
        assertEquals(FIXED_NOW, started.lastActivityAt)
        val play = plays.saved.single()
        assertEquals(started.playId, play.id)
        assertEquals("REBEL_PRINCESS", play.gameType)
        assertNull(play.finishedAt)
        assertEquals(RebelPrincessPlayStatus.RUNNING, rebelPrincessPlays.saved.single().status)
    }

    @Test
    fun `two seats are refused on the seats field and create nothing`() {
        val error = assertFailsWith<InvalidFieldException> { start(listOf(seat(anna), seat(ben))) }

        assertEquals("seats", error.field)
        assertEquals(ErrorCode.INVALID_INPUT, error.code)
        assertEquals(emptyList(), plays.saved)
        assertEquals(emptyList(), rebelPrincessPlays.saved)
    }

    @Test
    fun `seven seats are refused on the seats field and create nothing`() {
        val seven = listOf(seat(anna), seat(ben), seat(cem), guestSeat("A"), guestSeat("B"), guestSeat("C"), guestSeat("D"))

        val error = assertFailsWith<InvalidFieldException> { start(seven) }

        assertEquals("seats", error.field)
        assertEquals(emptyList(), plays.saved)
        assertEquals(emptyList(), rebelPrincessPlays.saved)
    }

    @Test
    fun `a player seated twice is refused as an invalid line-up and creates nothing`() {
        assertFailsWith<InvalidLineUpException> {
            start(listOf(seat(anna), seat(anna), seat(cem)))
        }

        assertEquals(emptyList(), plays.saved)
        assertEquals(emptyList(), rebelPrincessPlays.saved)
    }

    @Test
    fun `an unknown play id is not found`() {
        assertFailsWith<NotFoundException> {
            getUseCase.progress(SharedLoginActor(circle.id), "lunch-crew", PlayId("no-such-play"))
        }
    }

    private fun start(seats: List<SeatHolder>): RebelPrincessPlayProgress =
        startUseCase.start(StartRebelPrincessPlay.Command(SharedLoginActor(circle.id), "lunch-crew", seats))

    private fun seat(player: Player) = SeatHolder(player.id.value, null)

    private fun guestSeat(name: String) = SeatHolder(null, name)
}
