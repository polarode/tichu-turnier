package mittag.core.infra.persistence

import mittag.core.domain.Circle
import mittag.core.domain.CircleId
import mittag.core.domain.GuestParticipant
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayParticipant
import mittag.core.domain.Player
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayerParticipant
import mittag.main.Application
import mittag.testsupport.PostgresBackedIntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Integration test of deleting a core Play against PostgreSQL: the Play and its seats are removed, and no read
 * lists it any more, while another Play of the same Circle keeps its seats. Each test works in a fresh Circle, so
 * the shared database cannot leak one test's Plays into another's reads. The Game Type is SKAT, which has no rows of
 * its own, so only the core rows are involved.
 */
@SpringBootTest(classes = [Application::class])
class JpaPlayRepositoryIntegrationTest(
    @Autowired private val springData: SpringDataPlayRepository,
    @Autowired private val participants: SpringDataPlayParticipantRepository,
    @Autowired private val springDataCircles: SpringDataCircleRepository,
    @Autowired private val springDataPlayers: SpringDataPlayerRepository,
    @Autowired transactionManager: PlatformTransactionManager,
) : PostgresBackedIntegrationTest() {

    /** A delete runs inside its caller's transaction in the app, as a use case's; the test gives it one. */
    private val transaction = TransactionTemplate(transactionManager)

    private val plays = JpaPlayRepository(springData, participants)
    private val circles = JpaCircleRepository(springDataCircles)
    private val players = JpaPlayerRepository(springDataPlayers)

    @Test
    fun `deleting a Play removes it from every read and leaves the other Play and its seats untouched`() {
        val circle = newCircle()
        val anna = newPlayer("Anna")
        val ben = newPlayer("Ben")
        val deleted = savePlay(
            circle,
            finishedAt = null,
            lastActivityAt = "2026-02-01T18:00:00Z",
            PlayerParticipant(0, anna),
            GuestParticipant(1, "Zoe"),
        )
        val kept = savePlay(
            circle,
            finishedAt = "2026-02-01T19:00:00Z",
            lastActivityAt = "2026-02-01T19:00:00Z",
            PlayerParticipant(0, ben),
            GuestParticipant(1, "Max"),
        )

        transaction.executeWithoutResult { plays.delete(deleted.id) }

        assertNull(plays.find(deleted.id))
        assertEquals(emptyList(), participants.findByPlayIdOrderBySeatAsc(deleted.id.value))
        assertEquals(emptyList(), plays.findRunning(circle.id))
        assertEquals(listOf(kept.id), plays.findRecent(circle.id, 10).map { it.id })
        assertEquals(kept, plays.find(kept.id))
    }

    @Test
    fun `deleting an unknown Play does nothing and leaves the stored Plays as they are`() {
        val circle = newCircle()
        val kept = savePlay(
            circle,
            finishedAt = null,
            lastActivityAt = "2026-02-01T18:00:00Z",
            GuestParticipant(0, "Zoe"),
        )

        transaction.executeWithoutResult { plays.delete(PlayId(UUID.randomUUID().toString())) }

        assertEquals(kept, plays.find(kept.id))
    }

    private fun newCircle(): Circle = circles.save(
        Circle(
            id = CircleId(UUID.randomUUID().toString()),
            slug = "c${UUID.randomUUID().toString().take(8)}",
            name = "Lunch",
            sharedLoginPasswordHash = "hash",
            createdAt = Instant.now(),
        ),
    )

    /** A Player with a name unique across the shared database, so tests never collide on the name key. */
    private fun newPlayer(name: String): PlayerId {
        val id = PlayerId(UUID.randomUUID().toString())
        players.save(Player(id, "$name ${UUID.randomUUID().toString().take(8)}", Instant.now()))
        return id
    }

    private fun savePlay(
        circle: Circle,
        finishedAt: String?,
        lastActivityAt: String,
        vararg seats: PlayParticipant,
    ): Play {
        val activity = Instant.parse(lastActivityAt)
        return plays.save(
            Play(
                id = PlayId(UUID.randomUUID().toString()),
                circleId = circle.id,
                gameType = "SKAT",
                startedAt = activity,
                lastActivityAt = activity,
                finishedAt = finishedAt?.let { Instant.parse(it) },
                participants = seats.toList(),
            ),
        )
    }
}
