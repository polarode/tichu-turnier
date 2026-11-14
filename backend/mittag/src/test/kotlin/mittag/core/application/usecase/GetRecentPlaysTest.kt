package mittag.core.application.usecase

import mittag.core.application.api.GuestSeat
import mittag.core.application.api.PlayerSeat
import mittag.core.application.api.PlayListItem
import mittag.core.domain.CircleId
import mittag.core.domain.GameType
import mittag.core.domain.PlayDetails
import mittag.core.domain.PlayDetailsSource
import mittag.core.domain.GuestParticipant
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayParticipant
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.SharedLoginActor
import mittag.core.vocabulary.ForbiddenException
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Pure unit tests for the recent Plays of a Circle over in-memory fakes: no Spring, no database. Each test names one
 * rule of the recent-Plays spec (glossary: Play, Game Type; issue #216). The players are the fixture's: Anna is
 * `player-1`, Ben is `player-2`.
 */
class GetRecentPlaysTest {

    private val fixture = CircleFixture()
    private val circle = fixture.create(slug = "lunch-crew")
    private val plays = InMemoryPlayRepository()

    init {
        fixture.addPlayer("lunch-crew", fixture.owner, "Anna")
        fixture.addPlayer("lunch-crew", fixture.owner, "Ben")
    }

    private fun useCase(vararg sources: PlayDetailsSource) = GetRecentPlaysCommand(
        fixture.circles,
        CircleAccessPolicy(fixture.admins),
        plays,
        fixture.players,
        sources.toList(),
    )

    /** The details a stub source hands out: a marker class carrying a text, so a test can compare them. */
    private data class StubDetails(val text: String) : PlayDetails

    /** A source for [gameType] that answers `details of <id>` for every id it is asked for, and records each call. */
    private class StubSource(override val gameType: GameType) : PlayDetailsSource {
        val calls = mutableListOf<List<PlayId>>()

        override fun detailsOf(playIds: Collection<PlayId>): Map<PlayId, PlayDetails> {
            calls += playIds.toList()
            return playIds.associateWith { StubDetails("details of ${it.value}") }
        }
    }

    @Disabled
    @Test
    fun `lists the last five plays of the circle, newest first`() {
        for (n in 1..6) {
            plays.save(play("play-$n", circle.id, "TICHU", "2026-02-0${n}T18:00:00Z", PlayerParticipant(0, PlayerId("player-1"))))
        }

        val recent = useCase().recent(fixture.owner, "lunch-crew")

        assertEquals(
            listOf("play-6", "play-5", "play-4", "play-3", "play-2"),
            recent.map { it.playId.value },
        )
    }

    @Test
    fun `plays with the same start are ordered by play id, descending`() {
        plays.save(play("a-play", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1"))))
        plays.save(play("c-play", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1"))))
        plays.save(play("b-play", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1"))))

        val recent = useCase().recent(fixture.owner, "lunch-crew")

        assertEquals(listOf("c-play", "b-play", "a-play"), recent.map { it.playId.value })
    }

    @Test
    fun `a play still in progress is left out of the recent plays`() {
        plays.save(play("play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1"))))
        plays.save(
            play(
                "play-2", circle.id, "TICHU", "2026-02-02T18:00:00Z", PlayerParticipant(0, PlayerId("player-1")),
                finished = false,
            ),
        )

        assertEquals(listOf("play-1"), useCase().recent(fixture.owner, "lunch-crew").map { it.playId.value })
    }

    @Test
    fun `plays are ordered by their last activity, not by their start`() {
        plays.save(
            play(
                "started-first", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1")),
                lastActivityAt = "2026-02-10T18:00:00Z",
            ),
        )
        plays.save(
            play(
                "started-later", circle.id, "TICHU", "2026-02-05T18:00:00Z", PlayerParticipant(0, PlayerId("player-1")),
                lastActivityAt = "2026-02-06T18:00:00Z",
            ),
        )

        assertEquals(
            listOf("started-first", "started-later"),
            useCase().recent(fixture.owner, "lunch-crew").map { it.playId.value },
        )
    }

    @Test
    fun `plays of another circle are not listed`() {
        plays.save(play("play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1"))))
        val other = fixture.create(name = "Other Crew", slug = "other-crew")
        plays.save(play("play-2", other.id, "TICHU", "2026-02-03T18:00:00Z", PlayerParticipant(0, PlayerId("player-2"))))

        assertEquals(listOf("play-1"), useCase().recent(fixture.owner, "lunch-crew").map { it.playId.value })
    }

    @Test
    fun `attaches the details of the game type's source and gives null for a type without one`() {
        val tichu = StubSource(GameType("TICHU"))
        plays.save(play("play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1"))))
        plays.save(play("play-2", circle.id, "SKAT", "2026-02-02T18:00:00Z", PlayerParticipant(0, PlayerId("player-2"))))

        val recent = useCase(tichu).recent(fixture.owner, "lunch-crew")

        assertEquals(listOf<PlayDetails?>(null, StubDetails("details of play-1")), recent.map { it.details })
        assertEquals("SKAT", recent[0].gameType)
        assertEquals("TICHU", recent[1].gameType)
    }

    @Test
    fun `asks each game type's source once with all of its play ids`() {
        val tichu = StubSource(GameType("TICHU"))
        plays.save(play("play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1"))))
        plays.save(play("play-2", circle.id, "SKAT", "2026-02-02T18:00:00Z", PlayerParticipant(0, PlayerId("player-2"))))
        plays.save(play("play-3", circle.id, "TICHU", "2026-02-03T18:00:00Z", PlayerParticipant(0, PlayerId("player-1"))))

        useCase(tichu).recent(fixture.owner, "lunch-crew")

        assertEquals(1, tichu.calls.size)
        assertEquals(listOf(PlayId("play-3"), PlayId("play-1")), tichu.calls.single())
    }

    @Test
    fun `a source that leaves out a play id is an invariant breach that names the play`() {
        val broken = object : PlayDetailsSource {
            override val gameType = GameType("TICHU")
            override fun detailsOf(playIds: Collection<PlayId>): Map<PlayId, PlayDetails> = emptyMap()
        }
        plays.save(play("play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1"))))

        val error = assertFailsWith<IllegalStateException> {
            useCase(broken).recent(fixture.owner, "lunch-crew")
        }

        assertTrue(error.message!!.contains("play-1"), "message names the play: ${error.message}")
    }

    @Test
    fun `names the player seats and gives a guest seat its guest name`() {
        plays.save(
            play(
                "play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z",
                PlayerParticipant(0, PlayerId("player-1")),
                GuestParticipant(1, "Dora"),
            ),
        )

        val recent = useCase().recent(fixture.owner, "lunch-crew").single()

        assertEquals(
            listOf(
                PlayerSeat(seat = 0, playerId = PlayerId("player-1"), name = "Anna"),
                GuestSeat(seat = 1, guestName = "Dora"),
            ),
            recent.participants,
        )
    }

    @Test
    fun `an empty circle lists no plays`() {
        assertEquals(emptyList<PlayListItem>(), useCase().recent(fixture.owner, "lunch-crew"))
    }

    @Test
    fun `a shared login of another circle is refused as forbidden`() {
        val other = fixture.create(name = "Other Crew", slug = "other-crew")

        assertFailsWith<ForbiddenException> {
            useCase().recent(SharedLoginActor(other.id), "lunch-crew")
        }
    }

    private fun play(
        id: String,
        circleId: CircleId,
        gameType: String,
        startedAt: String,
        vararg participants: PlayParticipant,
        lastActivityAt: String = startedAt,
        finished: Boolean = true,
    ): Play = Play(
        id = PlayId(id),
        circleId = circleId,
        gameType = gameType,
        startedAt = Instant.parse(startedAt),
        lastActivityAt = Instant.parse(lastActivityAt),
        finishedAt = if (finished) Instant.parse(lastActivityAt) else null,
        participants = participants.toList(),
    )
}
