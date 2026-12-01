package mittag.tichu.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.application.usecase.CircleFixture
import mittag.core.application.usecase.FIXED_NOW
import mittag.core.application.usecase.InMemoryPlayRepository
import mittag.core.application.usecase.SequentialIdGenerator
import mittag.core.domain.Actor
import mittag.core.domain.GuestParticipant
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.SharedLoginActor
import mittag.core.vocabulary.ForbiddenException
import mittag.core.vocabulary.InvalidFieldException
import mittag.core.vocabulary.InvalidLineUpException
import mittag.core.vocabulary.NotFoundException
import mittag.tichu.application.api.RecordTichuGame
import mittag.tichu.application.api.SeatHolder
import mittag.tichu.domain.GuestOccupant
import mittag.tichu.domain.PlayerOccupant
import mittag.tichu.vocabulary.GameInvalidException
import org.junit.jupiter.api.Test
import tichu.rules.TichuCall
import java.time.Clock
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Pure unit tests for recording a Tichu Standalone Game over in-memory fakes: no Spring, no database.
 * Each test names one rule of the Tichu recording spec (glossary: Game, Standalone Game, Guest, Play;
 * issue #212). Expected values are hand-worked from the Tichu rules, not recomputed from the code.
 */
class RecordTichuGameTest {

    private val fixture = CircleFixture()
    private val circle = fixture.create(slug = "lunch-crew")
    private val anna = fixture.addPlayer("lunch-crew", fixture.owner, "Anna")
    private val ben = fixture.addPlayer("lunch-crew", fixture.owner, "Ben")
    private val plays = InMemoryPlayRepository()
    private val games = InMemoryTichuGameRepository()
    private val useCase = RecordTichuGameCommand(
        fixture.circles,
        CircleAccessPolicy(fixture.admins),
        fixture.players,
        plays,
        games,
        SequentialIdGenerator("play"),
        Clock.fixed(FIXED_NOW, ZoneOffset.UTC),
    )

    @Test
    fun `a shared login records a game of two players and two guests as a play, scored by the tichu rules`() {
        val result = record(
            teams = listOf(
                team(60, seat(playerId = anna.id.value, position = 1), seat(guestName = "  Sam   Lee ", position = 4)),
                team(40, seat(playerId = ben.id.value, position = 2), seat(guestName = "Dora", position = 3)),
            ),
        )

        val play = plays.saved.single()
        assertEquals(result.playId, play.id)
        assertEquals("TICHU", play.gameType)
        assertEquals(FIXED_NOW, play.startedAt)
        assertEquals(FIXED_NOW, play.lastActivityAt)
        assertEquals(FIXED_NOW, play.finishedAt)
        assertEquals(
            listOf(
                PlayerParticipant(0, PlayerId(anna.id.value)),
                GuestParticipant(1, "Sam Lee"),
                PlayerParticipant(2, PlayerId(ben.id.value)),
                GuestParticipant(3, "Dora"),
            ),
            play.participants,
        )
        val game = games.saved.single()
        assertEquals(play.id, game.playId)
        assertEquals(1, game.number)
        assertEquals(
            listOf(
                PlayerOccupant(PlayerId(anna.id.value)),
                GuestOccupant("Sam Lee"),
                PlayerOccupant(PlayerId(ben.id.value)),
                GuestOccupant("Dora"),
            ),
            game.teams.flatMap { team -> team.seats.map { it.occupant } },
        )
        assertEquals(listOf(60, 40), result.teams.map { it.score })
    }

    @Test
    fun `a successful small tichu call adds its 100 bonus to the team that made it`() {
        val result = record(
            teams = listOf(
                team(60, seat(playerId = anna.id.value, position = 1, call = TichuCall.SMALL), seat(guestName = "Sam", position = 4)),
                team(40, seat(playerId = ben.id.value, position = 2), seat(guestName = "Dora", position = 3)),
            ),
        )

        assertEquals(listOf(160, 40), result.teams.map { it.score })
    }

    @Test
    fun `an unknown circle slug is refused as not found and records nothing`() {
        assertFailsWith<NotFoundException> { record(standardTeams(), slug = "no-such-crew") }

        assertNothingSaved()
    }

    @Test
    fun `a shared login of another circle is refused as forbidden and records nothing`() {
        val other = fixture.create(name = "Other Crew", slug = "other-crew")

        assertFailsWith<ForbiddenException> { record(standardTeams(), actor = SharedLoginActor(other.id)) }

        assertNothingSaved()
    }

    @Test
    fun `the same player in two seats is refused as an invalid line-up on the seats field`() {
        val error = assertFailsWith<InvalidLineUpException> {
            record(
                listOf(
                    team(60, seat(playerId = anna.id.value, position = 1), seat(playerId = anna.id.value, position = 4)),
                    team(40, seat(playerId = ben.id.value, position = 2), seat(guestName = "Dora", position = 3)),
                ),
            )
        }

        assertEquals("seats", error.field)
        assertNothingSaved()
    }

    @Test
    fun `a player of another circle is refused as an invalid line-up and records nothing`() {
        val other = fixture.create(name = "Other Crew", slug = "other-crew")
        val zoe = fixture.addPlayer("other-crew", SharedLoginActor(other.id), "Zoe")

        assertFailsWith<InvalidLineUpException> {
            record(
                listOf(
                    team(60, seat(playerId = anna.id.value, position = 1), seat(playerId = zoe.id.value, position = 4)),
                    team(40, seat(playerId = ben.id.value, position = 2), seat(guestName = "Dora", position = 3)),
                ),
            )
        }

        assertNothingSaved()
    }

    @Test
    fun `an unknown player id is refused as an invalid line-up and records nothing`() {
        assertFailsWith<InvalidLineUpException> {
            record(
                listOf(
                    team(60, seat(playerId = "no-such-player", position = 1), seat(guestName = "Sam", position = 4)),
                    team(40, seat(playerId = ben.id.value, position = 2), seat(guestName = "Dora", position = 3)),
                ),
            )
        }

        assertNothingSaved()
    }

    @Test
    fun `two guests whose names differ only in case and spacing are refused as an invalid line-up`() {
        assertFailsWith<InvalidLineUpException> {
            record(
                listOf(
                    team(60, seat(playerId = anna.id.value, position = 1), seat(guestName = "Sam", position = 4)),
                    team(40, seat(playerId = ben.id.value, position = 2), seat(guestName = " sam ", position = 3)),
                ),
            )
        }

        assertNothingSaved()
    }

    @Test
    fun `a guest named like a player of the circle is refused as an invalid line-up`() {
        assertFailsWith<InvalidLineUpException> {
            record(
                listOf(
                    team(60, seat(playerId = anna.id.value, position = 1), seat(guestName = "Sam", position = 4)),
                    team(40, seat(playerId = ben.id.value, position = 2), seat(guestName = "  ANNA ", position = 3)),
                ),
            )
        }

        assertNothingSaved()
    }

    @Test
    fun `a blank guest name is refused as an invalid line-up`() {
        assertFailsWith<InvalidLineUpException> {
            record(
                listOf(
                    team(60, seat(playerId = anna.id.value, position = 1), seat(guestName = "   ", position = 4)),
                    team(40, seat(playerId = ben.id.value, position = 2), seat(guestName = "Dora", position = 3)),
                ),
            )
        }

        assertNothingSaved()
    }

    @Test
    fun `a guest name longer than 40 characters after normalising is refused as an invalid line-up`() {
        assertFailsWith<InvalidLineUpException> {
            record(
                listOf(
                    team(60, seat(playerId = anna.id.value, position = 1), seat(guestName = "g".repeat(41), position = 4)),
                    team(40, seat(playerId = ben.id.value, position = 2), seat(guestName = "Dora", position = 3)),
                ),
            )
        }

        assertNothingSaved()
    }

    @Test
    fun `base scores that do not sum to 100 are refused on the base score field`() {
        val error = assertFailsWith<GameInvalidException> {
            record(
                listOf(
                    team(60, seat(playerId = anna.id.value, position = 1), seat(guestName = "Sam", position = 4)),
                    team(50, seat(playerId = ben.id.value, position = 2), seat(guestName = "Dora", position = 3)),
                ),
            )
        }

        assertEquals("baseScore", error.field)
        assertNothingSaved()
    }

    @Test
    fun `positions that repeat without a double win are refused on the position field`() {
        val error = assertFailsWith<GameInvalidException> {
            record(
                listOf(
                    team(60, seat(playerId = anna.id.value, position = 1), seat(guestName = "Sam", position = 1)),
                    team(40, seat(playerId = ben.id.value, position = 3), seat(guestName = "Dora", position = 4)),
                ),
            )
        }

        assertEquals("position", error.field)
        assertNothingSaved()
    }

    @Test
    fun `more than three bombs in one seat are refused on the bombs field`() {
        val error = assertFailsWith<GameInvalidException> {
            record(
                listOf(
                    team(60, seat(playerId = anna.id.value, position = 1, bombs = 4), seat(guestName = "Sam", position = 4)),
                    team(40, seat(playerId = ben.id.value, position = 2), seat(guestName = "Dora", position = 3)),
                ),
            )
        }

        assertEquals("bombs", error.field)
        assertNothingSaved()
    }

    @Test
    fun `a game without exactly two teams is refused on the teams field`() {
        val error = assertFailsWith<InvalidFieldException> {
            record(listOf(team(100, seat(playerId = anna.id.value, position = 1), seat(guestName = "Sam", position = 2))))
        }

        assertEquals("teams", error.field)
        assertNothingSaved()
    }

    /** Two Players and two Guests, scoring 60 and 40 with no calls: a valid line-up to break one rule at a time. */
    private fun standardTeams(): List<RecordTichuGame.Team> = listOf(
        team(60, seat(playerId = anna.id.value, position = 1), seat(guestName = "Sam", position = 4)),
        team(40, seat(playerId = ben.id.value, position = 2), seat(guestName = "Dora", position = 3)),
    )

    private fun assertNothingSaved() {
        assertEquals(emptyList(), plays.saved)
        assertEquals(emptyList(), games.saved)
    }

    private fun seat(
        playerId: String? = null,
        guestName: String? = null,
        position: Int? = null,
        call: TichuCall = TichuCall.NONE,
        bombs: Int = 0,
    ) = RecordTichuGame.Seat(SeatHolder(playerId, guestName), position, call, bombs)

    private fun team(baseScore: Int, first: RecordTichuGame.Seat, second: RecordTichuGame.Seat) =
        RecordTichuGame.Team(baseScore, listOf(first, second))

    private fun record(
        teams: List<RecordTichuGame.Team>,
        actor: Actor = SharedLoginActor(circle.id),
        slug: String = "lunch-crew",
        beschiss: Boolean = false,
    ) = useCase.record(RecordTichuGame.Command(actor, slug, beschiss, teams))
}
