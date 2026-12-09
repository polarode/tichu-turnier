package mittag.rebelprincess.application.usecase

import mittag.core.application.api.SeatHolder
import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.application.usecase.CircleFixture
import mittag.core.application.usecase.FIXED_NOW
import mittag.core.application.usecase.InMemoryPlayRepository
import mittag.core.application.usecase.SequentialIdGenerator
import mittag.core.domain.PlayId
import mittag.core.domain.Player
import mittag.core.domain.SharedLoginActor
import mittag.core.vocabulary.NotFoundException
import mittag.core.vocabulary.PlayStateException
import mittag.rebelprincess.application.api.CorrectRebelPrincessRound
import mittag.rebelprincess.application.api.DeleteRebelPrincessRound
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.application.api.RecordRebelPrincessRound
import mittag.rebelprincess.application.api.StartRebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayStatus
import mittag.rebelprincess.domain.RoundCard
import mittag.rebelprincess.domain.Standing
import mittag.rebelprincess.vocabulary.GameInvalidException
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pure unit tests for correcting and deleting a Round of a running Rebel Princess Play over in-memory fakes. A correction
 * keeps its Round's number and time; a deletion renumbers the later Rounds down so the numbers stay 1 to n (glossary: Round).
 * Expected values are worked by hand: a Single Fairy Round has 5 Proposals, a Masquerade Ball Round 14 with 3 players.
 */
class CorrectAndDeleteRebelPrincessRoundUseCasesTest {

    private val fixture = CircleFixture()
    private val circle = fixture.create(slug = "lunch-crew")
    private val anna = fixture.addPlayer("lunch-crew", fixture.owner, "Anna")
    private val ben = fixture.addPlayer("lunch-crew", fixture.owner, "Ben")
    private val cem = fixture.addPlayer("lunch-crew", fixture.owner, "Cem")
    private val plays = InMemoryPlayRepository()
    private val rebelPrincessPlays = InMemoryRebelPrincessPlayRepository()
    private val clock = StepClock(FIXED_NOW)
    private val policy = CircleAccessPolicy(fixture.admins)
    private val actor = SharedLoginActor(circle.id)

    private val startUseCase = StartRebelPrincessPlayCommand(
        fixture.circles, policy, fixture.players, plays, rebelPrincessPlays, SequentialIdGenerator("play"), clock,
    )
    private val recordUseCase = RecordRebelPrincessRoundCommand(
        fixture.circles, policy, fixture.players, plays, rebelPrincessPlays, clock,
    )
    private val correctUseCase = CorrectRebelPrincessRoundCommand(
        fixture.circles, policy, fixture.players, plays, rebelPrincessPlays, clock,
    )
    private val deleteUseCase = DeleteRebelPrincessRoundCommand(
        fixture.circles, policy, fixture.players, plays, rebelPrincessPlays, clock,
    )

    @Test
    fun `correcting round one to single fairy replaces its card and seats, keeps its number and time, and bumps activity`() {
        val playId = startPlay()
        record(playId, RoundCard.MASQUERADE_BALL, listOf(seat(anna, 2), seat(ben, 10), seat(cem, 2)))
        val correctedAt = Instant.parse("2026-01-01T13:00:00Z")
        clock.now = correctedAt

        val corrected = correct(playId, 1, RoundCard.SINGLE_FAIRY, listOf(seat(anna, -1), seat(ben, 3), seat(cem, 3)))

        val round = corrected.rounds.single()
        assertEquals(1, round.number)
        assertEquals(RoundCard.SINGLE_FAIRY, round.card)
        assertEquals(FIXED_NOW, round.recordedAt)
        assertEquals(
            listOf(
                Standing(seat = 0, total = -1, average = -1.0, roundsPlayed = 1),
                Standing(seat = 1, total = 3, average = 3.0, roundsPlayed = 1),
                Standing(seat = 2, total = 3, average = 3.0, roundsPlayed = 1),
            ),
            corrected.totals,
        )
        assertEquals(correctedAt, corrected.lastActivityAt)
        assertEquals(correctedAt, plays.saved.single().lastActivityAt)
    }

    @Test
    fun `a correction with a broken sum is refused on the proposals field and the round stays as it was`() {
        val playId = startPlay()
        record(playId, RoundCard.MASQUERADE_BALL, listOf(seat(anna, 2), seat(ben, 10), seat(cem, 2)))

        val error = assertFailsWith<GameInvalidException> {
            correct(playId, 1, RoundCard.SINGLE_FAIRY, listOf(seat(anna, 0), seat(ben, 0), seat(cem, 0)))
        }

        assertEquals("proposals", error.field)
        val stored = rebelPrincessPlays.saved.single().rounds.single()
        assertEquals(RoundCard.MASQUERADE_BALL, stored.card)
        assertEquals(listOf(2, 10, 2), stored.seats.map { it.proposals })
    }

    @Test
    fun `a correction marks a round Beschiss, and a later one with the mark false clears it while the total stays the same`() {
        val playId = startPlay()
        record(playId, RoundCard.MASQUERADE_BALL, listOf(seat(anna, 2), seat(ben, 10), seat(cem, 2)))

        val marked = correct(
            playId, 1, RoundCard.MASQUERADE_BALL, listOf(seat(anna, 2), seat(ben, 10), seat(cem, 2)), beschiss = true,
        )
        assertTrue(marked.rounds.single().beschiss)
        assertEquals(listOf(2, 10, 2), marked.totals.map { it.total })

        val cleared = correct(
            playId, 1, RoundCard.MASQUERADE_BALL, listOf(seat(anna, 2), seat(ben, 10), seat(cem, 2)), beschiss = false,
        )
        assertFalse(cleared.rounds.single().beschiss)
        assertFalse(rebelPrincessPlays.saved.single().rounds.single().beschiss)
        assertEquals(listOf(2, 10, 2), cleared.totals.map { it.total })
    }

    @Test
    fun `a correction that names no Beschiss mark keeps the one the round carries`() {
        val playId = startPlay()
        record(playId, RoundCard.MASQUERADE_BALL, listOf(seat(anna, 2), seat(ben, 10), seat(cem, 2)))
        correct(playId, 1, RoundCard.MASQUERADE_BALL, listOf(seat(anna, 4), seat(ben, 4), seat(cem, 6)), beschiss = true)

        // A client that does not know the flag sends nothing for it, and the mark it cannot see stays.
        val corrected = correct(playId, 1, RoundCard.SINGLE_FAIRY, listOf(seat(anna, 3), seat(ben, 1), seat(cem, 1)))

        assertTrue(corrected.rounds.single().beschiss)
        assertTrue(rebelPrincessPlays.saved.single().rounds.single().beschiss)
    }

    @Test
    fun `correcting a round number that does not exist is not found`() {
        val playId = startPlay()
        record(playId, RoundCard.MASQUERADE_BALL, listOf(seat(anna, 2), seat(ben, 10), seat(cem, 2)))

        assertFailsWith<NotFoundException> {
            correct(playId, 5, RoundCard.MASQUERADE_BALL, listOf(seat(anna, 2), seat(ben, 10), seat(cem, 2)))
        }
    }

    @Test
    fun `deleting round one of three renumbers the later rounds to one and two with their contents`() {
        val playId = startPlay()
        record(playId, RoundCard.MASQUERADE_BALL, listOf(seat(anna, 2), seat(ben, 10), seat(cem, 2)))
        record(playId, RoundCard.MASQUERADE_BALL, listOf(seat(anna, 4), seat(ben, 4), seat(cem, 6)))
        record(playId, RoundCard.MASQUERADE_BALL, listOf(seat(anna, 1), seat(ben, 1), seat(cem, 12)))

        val deleted = delete(playId, 1)

        assertEquals(listOf(1, 2), deleted.rounds.map { it.number })
        assertEquals(listOf(listOf(4, 4, 6), listOf(1, 1, 12)), deleted.rounds.map { round -> round.seats.map { it.proposals } })
        assertEquals(listOf(1, 2), rebelPrincessPlays.saved.single().rounds.map { it.number })
    }

    @Test
    fun `correcting or deleting a round of a play that is not running is refused as a play state conflict`() {
        val playId = startPlay()
        record(playId, RoundCard.MASQUERADE_BALL, listOf(seat(anna, 2), seat(ben, 10), seat(cem, 2)))
        val running = rebelPrincessPlays.saved.single()
        rebelPrincessPlays.save(running.copy(status = RebelPrincessPlayStatus.FINISHED))

        assertFailsWith<PlayStateException> {
            correct(playId, 1, RoundCard.SINGLE_FAIRY, listOf(seat(anna, -1), seat(ben, 3), seat(cem, 3)))
        }
        assertFailsWith<PlayStateException> { delete(playId, 1) }
        assertTrue(rebelPrincessPlays.saved.single().rounds.size == 1)
    }

    private fun startPlay(): PlayId = startUseCase.start(
        StartRebelPrincessPlay.Command(actor, "lunch-crew", listOf(SeatHolder(anna.id.value, null), SeatHolder(ben.id.value, null), SeatHolder(cem.id.value, null))),
    ).playId

    private fun record(
        playId: PlayId,
        card: RoundCard,
        seats: List<RecordRebelPrincessRound.Seat>,
        beschiss: Boolean = false,
    ): RebelPrincessPlayProgress =
        recordUseCase.record(RecordRebelPrincessRound.Command(actor, "lunch-crew", playId, card, beschiss, seats))

    private fun correct(
        playId: PlayId,
        number: Int,
        card: RoundCard,
        seats: List<RecordRebelPrincessRound.Seat>,
        beschiss: Boolean? = null,
    ): RebelPrincessPlayProgress =
        correctUseCase.correct(CorrectRebelPrincessRound.Command(actor, "lunch-crew", playId, number, card, beschiss, seats))

    private fun delete(playId: PlayId, number: Int): RebelPrincessPlayProgress =
        deleteUseCase.delete(actor, "lunch-crew", playId, number)

    private fun seat(player: Player, proposals: Int) =
        RecordRebelPrincessRound.Seat(SeatHolder(player.id.value, null), proposals, null)
}
