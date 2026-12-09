package mittag.rebelprincess.application.usecase

import mittag.core.application.api.PlayerSeat
import mittag.core.application.api.SeatHolder
import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.application.usecase.CircleFixture
import mittag.core.application.usecase.FIXED_NOW
import mittag.core.application.usecase.InMemoryPlayRepository
import mittag.core.application.usecase.SequentialIdGenerator
import mittag.core.domain.PlayId
import mittag.core.domain.Player
import mittag.core.domain.SharedLoginActor
import mittag.core.vocabulary.InvalidLineUpException
import mittag.core.vocabulary.PlayStateException
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.application.api.RecordRebelPrincessRound
import mittag.rebelprincess.application.api.StartRebelPrincessPlay
import mittag.rebelprincess.domain.Princess
import mittag.rebelprincess.domain.RebelPrincessPlayStatus
import mittag.rebelprincess.domain.RoundCard
import mittag.rebelprincess.domain.Standing
import mittag.rebelprincess.vocabulary.GameInvalidException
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
 * Pure unit tests for recording a Round into a running Rebel Princess Play over in-memory fakes. Each test names one rule
 * of a Round (glossary: Round, Proposal, Princess, Round Card). Expected values are worked by hand from the rules: a
 * Masquerade Ball Round has 14 Proposals with 3 players and 15 with 4 (see RoundCard).
 */
class RecordRebelPrincessRoundUseCasesTest {

    private val fixture = CircleFixture()
    private val circle = fixture.create(slug = "lunch-crew")
    private val anna = fixture.addPlayer("lunch-crew", fixture.owner, "Anna")
    private val ben = fixture.addPlayer("lunch-crew", fixture.owner, "Ben")
    private val cem = fixture.addPlayer("lunch-crew", fixture.owner, "Cem")
    private val dan = fixture.addPlayer("lunch-crew", fixture.owner, "Dan")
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

    @Test
    fun `round one stores its card and seats, and each seat totals its proposals over the one round`() {
        val started = start(listOf(seat(anna), seat(ben), guestSeat("Sam")))

        val recorded = record(started.playId, RoundCard.MASQUERADE_BALL, listOf(
            roundSeat(seat(anna), 2),
            roundSeat(seat(ben), 10),
            roundSeat(guestSeat("Sam"), 2),
        ))

        val round = recorded.rounds.single()
        assertEquals(1, round.number)
        assertEquals(RoundCard.MASQUERADE_BALL, round.card)
        assertEquals(FIXED_NOW, round.recordedAt)
        assertEquals(listOf(0, 1, 2), round.seats.map { it.seat })
        assertEquals(listOf(2, 10, 2), round.seats.map { it.proposals })
        assertEquals(
            listOf(
                Standing(seat = 0, total = 2, average = 2.0, roundsPlayed = 1),
                Standing(seat = 1, total = 10, average = 10.0, roundsPlayed = 1),
                Standing(seat = 2, total = 2, average = 2.0, roundsPlayed = 1),
            ),
            recorded.totals,
        )
        assertEquals(RebelPrincessPlayStatus.RUNNING, recorded.status)
        assertEquals(1, rebelPrincessPlays.saved.single().rounds.size)
    }

    @Test
    fun `a player who joins in round two takes the next seat and sits in one round while the others sit in two`() {
        val started = start(listOf(seat(anna), seat(ben), seat(cem)))
        record(started.playId, RoundCard.MASQUERADE_BALL, listOf(
            roundSeat(seat(anna), 2), roundSeat(seat(ben), 10), roundSeat(seat(cem), 2),
        ))

        val recorded = record(started.playId, RoundCard.MASQUERADE_BALL, listOf(
            roundSeat(seat(anna), 3), roundSeat(seat(ben), 4), roundSeat(seat(cem), 5), roundSeat(seat(dan), 3),
        ))

        assertEquals(4, recorded.participants.size)
        val newcomer = recorded.participants[3] as PlayerSeat
        assertEquals(3, newcomer.seat)
        assertEquals(dan.id, newcomer.playerId)
        assertEquals(
            listOf(
                Standing(seat = 0, total = 5, average = 2.5, roundsPlayed = 2),
                Standing(seat = 1, total = 14, average = 7.0, roundsPlayed = 2),
                Standing(seat = 2, total = 7, average = 3.5, roundsPlayed = 2),
                Standing(seat = 3, total = 3, average = 3.0, roundsPlayed = 1),
            ),
            recorded.totals,
        )
    }

    @Test
    fun `a guest retyped in another case in round two maps to the seat it took in round one`() {
        val started = start(listOf(seat(anna), seat(ben), guestSeat("Sam")))
        record(started.playId, RoundCard.MASQUERADE_BALL, listOf(
            roundSeat(seat(anna), 2), roundSeat(seat(ben), 10), roundSeat(guestSeat("Sam"), 2),
        ))

        val recorded = record(started.playId, RoundCard.MASQUERADE_BALL, listOf(
            roundSeat(seat(anna), 4), roundSeat(seat(ben), 5), roundSeat(guestSeat("SAM"), 5),
        ))

        assertEquals(3, recorded.participants.size)
        // Round seats are in seat order, so the guest is the third seat of each Round.
        assertEquals(2, recorded.rounds[0].seats[2].seat)
        assertEquals(recorded.rounds[0].seats[2].seat, recorded.rounds[1].seats[2].seat)
        assertEquals(2, recorded.totals.single { it.seat == 2 }.roundsPlayed)
    }

    @Test
    fun `the same player twice in a round is refused as an invalid line-up and stores no round`() {
        val started = start(listOf(seat(anna), seat(ben), seat(cem)))

        assertFailsWith<InvalidLineUpException> {
            record(started.playId, RoundCard.MASQUERADE_BALL, listOf(
                roundSeat(seat(anna), 2), roundSeat(seat(anna), 10), roundSeat(seat(cem), 2),
            ))
        }

        assertTrue(rebelPrincessPlays.saved.single().rounds.isEmpty())
    }

    @Test
    fun `proposals summing past the round card's total are refused on the proposals field and store no round`() {
        val started = start(listOf(seat(anna), seat(ben), seat(cem), guestSeat("Sam")))

        val error = assertFailsWith<GameInvalidException> {
            record(started.playId, RoundCard.MASQUERADE_BALL, listOf(
                roundSeat(seat(anna), 4), roundSeat(seat(ben), 4), roundSeat(seat(cem), 4), roundSeat(guestSeat("Sam"), 4),
            ))
        }

        assertEquals("proposals", error.field)
        assertTrue(rebelPrincessPlays.saved.single().rounds.isEmpty())
    }

    @Test
    fun `a round recorded into a play that is not running is refused as a play state conflict`() {
        val started = start(listOf(seat(anna), seat(ben), seat(cem)))
        val running = rebelPrincessPlays.saved.single()
        rebelPrincessPlays.save(running.copy(status = RebelPrincessPlayStatus.FINISHED))

        assertFailsWith<PlayStateException> {
            record(started.playId, RoundCard.MASQUERADE_BALL, listOf(
                roundSeat(seat(anna), 2), roundSeat(seat(ben), 10), roundSeat(seat(cem), 2),
            ))
        }
    }

    @Test
    fun `a princess is stored with the seat that named it and is null for a seat that named none`() {
        val started = start(listOf(seat(anna), seat(ben), seat(cem)))

        val recorded = record(started.playId, RoundCard.MASQUERADE_BALL, listOf(
            roundSeat(seat(anna), 2, Princess.CINDERELLA), roundSeat(seat(ben), 10), roundSeat(seat(cem), 2),
        ))

        val seats = recorded.rounds.single().seats
        assertEquals(Princess.CINDERELLA, seats[0].princess)
        assertNull(seats[1].princess)
    }

    @Test
    fun `a round marked Beschiss stays marked while a round recorded after it is not`() {
        val started = start(listOf(seat(anna), seat(ben), seat(cem)))

        record(started.playId, RoundCard.MASQUERADE_BALL, listOf(
            roundSeat(seat(anna), 2), roundSeat(seat(ben), 10), roundSeat(seat(cem), 2),
        ), beschiss = true)
        val recorded = record(started.playId, RoundCard.MASQUERADE_BALL, listOf(
            roundSeat(seat(anna), 3), roundSeat(seat(ben), 6), roundSeat(seat(cem), 5),
        ))

        assertEquals(listOf(true, false), recorded.rounds.map { it.beschiss })
        assertEquals(listOf(true, false), rebelPrincessPlays.saved.single().rounds.map { it.beschiss })
    }

    private fun start(seats: List<SeatHolder>): RebelPrincessPlayProgress =
        startUseCase.start(StartRebelPrincessPlay.Command(actor, "lunch-crew", seats))

    private fun record(
        playId: PlayId,
        card: RoundCard,
        seats: List<RecordRebelPrincessRound.Seat>,
        beschiss: Boolean = false,
    ): RebelPrincessPlayProgress =
        recordUseCase.record(RecordRebelPrincessRound.Command(actor, "lunch-crew", playId, card, beschiss, seats))

    private fun seat(player: Player) = SeatHolder(player.id.value, null)

    private fun guestSeat(name: String) = SeatHolder(null, name)

    private fun roundSeat(holder: SeatHolder, proposals: Int, princess: Princess? = null) =
        RecordRebelPrincessRound.Seat(holder, proposals, princess)
}
