package mittag.core.application.usecase

import mittag.core.application.api.SeatHolder
import mittag.core.domain.GuestOccupant
import mittag.core.domain.GuestParticipant
import mittag.core.domain.Player
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayerOccupant
import mittag.core.domain.PlayerParticipant
import mittag.core.vocabulary.InvalidLineUpException
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Pure unit tests for resolving the line-up of one Play's Round (glossary: Play, Player, Guest) over plain values: no Spring,
 * no database. Each test names one seat rule. Anna is `player-1`, Ben `player-2`, Cara `player-3`; the Circle holds Anna and Ben.
 */
class LineUpsTest {

    private val anna = Player(PlayerId("player-1"), "Anna", Instant.parse("2026-01-01T12:00:00Z"))
    private val ben = Player(PlayerId("player-2"), "Ben", Instant.parse("2026-01-01T12:00:00Z"))
    private val cara = Player(PlayerId("player-3"), "Cara", Instant.parse("2026-01-01T12:00:00Z"))
    private val circle = mapOf(anna.id.value to anna, ben.id.value to ben)

    @Test
    fun `a new Play takes its Players and Guests as they are seated, in seat order`() {
        val lineUp = resolveLineUp(
            seats = listOf(SeatHolder(anna.id.value, null), SeatHolder(null, "Zoe")),
            circlePlayers = circle,
            participants = emptyList(),
        )

        assertEquals(listOf(PlayerOccupant(PlayerId("player-1")), GuestOccupant("Zoe")), lineUp.occupants)
        assertEquals(
            listOf(PlayerParticipant(0, PlayerId("player-1")), GuestParticipant(1, "Zoe")),
            lineUp.joined,
        )
    }

    @Test
    fun `a Guest already in the Play resolves to its known name and does not join again`() {
        val lineUp = resolveLineUp(
            seats = listOf(SeatHolder(ben.id.value, null), SeatHolder(null, " zoe "), SeatHolder(cara.id.value, null)),
            circlePlayers = circle + (cara.id.value to cara),
            participants = listOf(
                PlayerParticipant(0, PlayerId("player-1")),
                PlayerParticipant(1, PlayerId("player-2")),
                GuestParticipant(2, "Zoe"),
            ),
        )

        assertEquals(
            listOf(PlayerOccupant(PlayerId("player-2")), GuestOccupant("Zoe"), PlayerOccupant(PlayerId("player-3"))),
            lineUp.occupants,
        )
        assertEquals(listOf(PlayerParticipant(3, PlayerId("player-3"))), lineUp.joined)
    }

    @Test
    fun `rejects a Player who sits in two seats`() {
        assertFailsWith<InvalidLineUpException> {
            resolveLineUp(
                seats = listOf(SeatHolder(anna.id.value, null), SeatHolder(anna.id.value, null)),
                circlePlayers = circle,
                participants = emptyList(),
            )
        }
    }

    @Test
    fun `rejects a Player who is not in the Circle`() {
        assertFailsWith<InvalidLineUpException> {
            resolveLineUp(
                seats = listOf(SeatHolder(cara.id.value, null)),
                circlePlayers = circle,
                participants = emptyList(),
            )
        }
    }

    @Test
    fun `rejects two Guests whose names differ only in case`() {
        assertFailsWith<InvalidLineUpException> {
            resolveLineUp(
                seats = listOf(SeatHolder(null, "Zoe"), SeatHolder(null, "zoe")),
                circlePlayers = circle,
                participants = emptyList(),
            )
        }
    }

    @Test
    fun `rejects a Guest named like a Player of the Circle`() {
        assertFailsWith<InvalidLineUpException> {
            resolveLineUp(
                seats = listOf(SeatHolder(null, "ANNA")),
                circlePlayers = circle,
                participants = emptyList(),
            )
        }
    }

    @Test
    fun `rejects a Guest with a blank name`() {
        assertFailsWith<InvalidLineUpException> {
            resolveLineUp(
                seats = listOf(SeatHolder(null, "   ")),
                circlePlayers = circle,
                participants = emptyList(),
            )
        }
    }
}
