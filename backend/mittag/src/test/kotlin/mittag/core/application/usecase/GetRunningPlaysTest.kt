package mittag.core.application.usecase

import mittag.core.application.api.GuestSeat
import mittag.core.application.api.PlayerSeat
import mittag.core.application.api.PlayListItem
import mittag.core.domain.CircleId
import mittag.core.domain.GameType
import mittag.core.domain.GuestParticipant
import mittag.core.domain.Play
import mittag.core.domain.PlayDetails
import mittag.core.domain.PlayDetailsSource
import mittag.core.domain.PlayId
import mittag.core.domain.PlayParticipant
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.SharedLoginActor
import mittag.core.vocabulary.ForbiddenException
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Pure unit tests for the running Plays of a Circle over in-memory fakes: no Spring, no database. A running Play is one
 * whose finishedAt is null (ADR 0005). Each test names one rule of the running-Plays spec. The players are the
 * fixture's: Anna is `player-1`, Ben is `player-2`.
 */
class GetRunningPlaysTest {

    private val fixture = CircleFixture()
    private val circle = fixture.create(slug = "lunch-crew")
    private val plays = InMemoryPlayRepository()

    init {
        fixture.addPlayer("lunch-crew", fixture.owner, "Anna")
        fixture.addPlayer("lunch-crew", fixture.owner, "Ben")
    }

    private fun useCase(vararg sources: PlayDetailsSource) = GetRunningPlaysCommand(
        fixture.circles,
        CircleAccessPolicy(fixture.admins),
        plays,
        fixture.players,
        sources.toList(),
    )

    /** The details a stub source hands out: a marker class carrying a text, so a test can compare them. */
    private data class StubDetails(val text: String) : PlayDetails

    /** A source for [gameType] that answers `details of <id>` for every id it is asked for. */
    private class StubSource(override val gameType: GameType) : PlayDetailsSource {
        override fun detailsOf(playIds: Collection<PlayId>): Map<PlayId, PlayDetails> =
            playIds.associateWith { StubDetails("details of ${it.value}") }
    }

    @Test
    fun `lists only the plays still in progress, newest activity first`() {
        plays.save(play("finished-1", circle.id, "TICHU", "2026-02-02T18:00:00Z", PlayerParticipant(0, PlayerId("player-1"))))
        plays.save(
            play(
                "running-old", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1")),
                finished = false,
            ),
        )
        plays.save(
            play(
                "running-new", circle.id, "SKAT", "2026-02-03T18:00:00Z", PlayerParticipant(0, PlayerId("player-2")),
                finished = false,
            ),
        )

        val running = useCase().running(fixture.owner, "lunch-crew")

        assertEquals(listOf("running-new", "running-old"), running.map { it.playId.value })
    }

    @Test
    fun `a running play started earlier but with later activity comes first`() {
        plays.save(
            play(
                "started-first", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1")),
                lastActivityAt = "2026-02-10T18:00:00Z", finished = false,
            ),
        )
        plays.save(
            play(
                "started-later", circle.id, "TICHU", "2026-02-05T18:00:00Z", PlayerParticipant(0, PlayerId("player-1")),
                lastActivityAt = "2026-02-06T18:00:00Z", finished = false,
            ),
        )

        assertEquals(
            listOf("started-first", "started-later"),
            useCase().running(fixture.owner, "lunch-crew").map { it.playId.value },
        )
    }

    @Test
    fun `plays with the same last activity are ordered by play id, descending`() {
        for (id in listOf("a-play", "c-play", "b-play")) {
            plays.save(
                play(
                    id, circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1")),
                    finished = false,
                ),
            )
        }

        assertEquals(
            listOf("c-play", "b-play", "a-play"),
            useCase().running(fixture.owner, "lunch-crew").map { it.playId.value },
        )
    }

    @Test
    fun `lists every running play, with no limit`() {
        for (n in 1..7) {
            plays.save(
                play(
                    "play-$n", circle.id, "TICHU", "2026-02-0${n}T18:00:00Z", PlayerParticipant(0, PlayerId("player-1")),
                    finished = false,
                ),
            )
        }

        assertEquals(7, useCase().running(fixture.owner, "lunch-crew").size)
    }

    @Test
    fun `attaches the details of the game type's source and gives null for a type without one`() {
        val tichu = StubSource(GameType("TICHU"))
        plays.save(
            play(
                "play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1")),
                finished = false,
            ),
        )
        plays.save(
            play(
                "play-2", circle.id, "SKAT", "2026-02-02T18:00:00Z", PlayerParticipant(0, PlayerId("player-2")),
                finished = false,
            ),
        )

        val running = useCase(tichu).running(fixture.owner, "lunch-crew")

        assertEquals(
            listOf<PlayDetails?>(null, StubDetails("details of play-1")),
            running.map { it.details },
        )
    }

    @Test
    fun `names the player seats and gives a guest seat its guest name`() {
        plays.save(
            play(
                "play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z",
                PlayerParticipant(0, PlayerId("player-1")),
                GuestParticipant(1, "Dora"),
                finished = false,
            ),
        )

        val running = useCase().running(fixture.owner, "lunch-crew").single()

        assertEquals(
            listOf(
                PlayerSeat(seat = 0, playerId = PlayerId("player-1"), name = "Anna"),
                GuestSeat(seat = 1, guestName = "Dora"),
            ),
            running.participants,
        )
    }

    @Test
    fun `plays of another circle are not listed`() {
        plays.save(
            play(
                "play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1")),
                finished = false,
            ),
        )
        val other = fixture.create(name = "Other Crew", slug = "other-crew")
        plays.save(
            play(
                "play-2", other.id, "TICHU", "2026-02-03T18:00:00Z", PlayerParticipant(0, PlayerId("player-2")),
                finished = false,
            ),
        )

        assertEquals(listOf("play-1"), useCase().running(fixture.owner, "lunch-crew").map { it.playId.value })
    }

    @Test
    fun `a circle without running plays lists none`() {
        plays.save(play("play-1", circle.id, "TICHU", "2026-02-01T18:00:00Z", PlayerParticipant(0, PlayerId("player-1"))))

        assertEquals(emptyList<PlayListItem>(), useCase().running(fixture.owner, "lunch-crew"))
    }

    @Test
    fun `a shared login of another circle is refused as forbidden`() {
        val other = fixture.create(name = "Other Crew", slug = "other-crew")

        assertFailsWith<ForbiddenException> {
            useCase().running(SharedLoginActor(other.id), "lunch-crew")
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
