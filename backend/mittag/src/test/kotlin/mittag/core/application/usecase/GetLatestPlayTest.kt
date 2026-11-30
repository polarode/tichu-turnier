package mittag.core.application.usecase

import mittag.core.application.api.LatestPlay
import mittag.core.application.api.LatestGuest
import mittag.core.application.api.LatestPlayer
import mittag.core.domain.CircleId
import mittag.core.domain.GameType
import mittag.core.domain.GuestParticipant
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayParticipant
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.SharedLoginActor
import mittag.core.vocabulary.ForbiddenException
import mittag.core.vocabulary.InvalidFieldException
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * Pure unit tests for reading the latest Play of a Game Type over in-memory fakes: no Spring, no database.
 * Each test names one rule of the latest-Play spec (glossary: Play, Game Type, Guest; issue #214).
 * The players are the fixture's: Anna is `player-1`, Ben is `player-2`.
 */
class GetLatestPlayTest {

    private val fixture = CircleFixture()
    private val circle = fixture.create(slug = "lunch-crew")
    private val plays = InMemoryPlayRepository()
    private val useCase = GetLatestPlayCommand(
        fixture.circles,
        CircleAccessPolicy(fixture.admins),
        GameTypes(listOf(GameType("TICHU"), GameType("SKAT"))),
        plays,
        fixture.players,
    )

    init {
        fixture.addPlayer("lunch-crew", fixture.owner, "Anna")
        fixture.addPlayer("lunch-crew", fixture.owner, "Ben")
    }

    @Test
    fun `returns the latest play of the game type with its seats in order and the players' names`() {
        plays.save(
            play(
                "play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z",
                PlayerParticipant(0, PlayerId("player-1")),
                PlayerParticipant(1, PlayerId("player-2")),
            ),
        )

        val latest = useCase.latest(fixture.owner, "lunch-crew", "TICHU")

        assertEquals(
            LatestPlay(
                playId = PlayId("play-1"),
                startedAt = Instant.parse("2026-02-01T18:00:00Z"),
                participants = listOf(
                    LatestPlayer(seat = 0, playerId = PlayerId("player-1"), name = "Anna"),
                    LatestPlayer(seat = 1, playerId = PlayerId("player-2"), name = "Ben"),
                ),
            ),
            latest,
        )
    }

    @Test
    fun `a guest seat carries its guest name and no player name`() {
        plays.save(
            play(
                "play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z",
                PlayerParticipant(0, PlayerId("player-1")),
                GuestParticipant(1, "Dora"),
            ),
        )

        val latest = useCase.latest(fixture.owner, "lunch-crew", "TICHU")

        assertEquals(
            listOf(
                LatestPlayer(seat = 0, playerId = PlayerId("player-1"), name = "Anna"),
                LatestGuest(seat = 1, guestName = "Dora"),
            ),
            latest?.participants,
        )
    }

    @Test
    fun `a seated player whose row is missing is an invariant breach, not a null name`() {
        plays.save(
            play(
                "play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z",
                PlayerParticipant(0, PlayerId("player-9")),
            ),
        )

        assertFailsWith<IllegalStateException> {
            useCase.latest(fixture.owner, "lunch-crew", "TICHU")
        }
    }

    @Test
    fun `returns null when the circle has no play of that game type`() {
        plays.save(
            play(
                "play-1", circle.id, "SKAT", "2026-02-01T18:00:00Z",
                PlayerParticipant(0, PlayerId("player-1")),
            ),
        )

        assertNull(useCase.latest(fixture.owner, "lunch-crew", "TICHU"))
    }

    @Test
    fun `a newer play of another game type is ignored`() {
        plays.save(
            play(
                "play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z",
                PlayerParticipant(0, PlayerId("player-1")),
            ),
        )
        plays.save(
            play(
                "play-2", circle.id, "SKAT", "2026-02-02T18:00:00Z",
                PlayerParticipant(0, PlayerId("player-2")),
            ),
        )

        assertEquals(PlayId("play-1"), useCase.latest(fixture.owner, "lunch-crew", "TICHU")?.playId)
    }

    @Test
    fun `a missing, blank or unregistered game type is refused as invalid on the game type field`() {
        for (raw in listOf(null, "", "   ", "CHESS")) {
            val error = assertFailsWith<InvalidFieldException> {
                useCase.latest(fixture.owner, "lunch-crew", raw)
            }
            assertEquals("gameType", error.field)
        }
    }

    @Test
    fun `a shared login of another circle is refused as forbidden`() {
        plays.save(
            play(
                "play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z",
                PlayerParticipant(0, PlayerId("player-1")),
            ),
        )
        val other = fixture.create(name = "Other Crew", slug = "other-crew")

        assertFailsWith<ForbiddenException> {
            useCase.latest(SharedLoginActor(other.id), "lunch-crew", "TICHU")
        }
    }

    @Test
    fun `a play of another circle is not returned`() {
        plays.save(
            play(
                "play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z",
                PlayerParticipant(0, PlayerId("player-1")),
            ),
        )
        val other = fixture.create(name = "Other Crew", slug = "other-crew")
        plays.save(
            play(
                "play-2", other.id, "TICHU", "2026-02-03T18:00:00Z",
                PlayerParticipant(0, PlayerId("player-2")),
            ),
        )

        assertEquals(PlayId("play-1"), useCase.latest(fixture.owner, "lunch-crew", "TICHU")?.playId)
    }

    private fun play(
        id: String,
        circleId: CircleId,
        gameType: String,
        startedAt: String,
        vararg participants: PlayParticipant,
    ): Play = Play(
        id = PlayId(id),
        circleId = circleId,
        gameType = gameType,
        startedAt = Instant.parse(startedAt),
        participants = participants.toList(),
    )
}
