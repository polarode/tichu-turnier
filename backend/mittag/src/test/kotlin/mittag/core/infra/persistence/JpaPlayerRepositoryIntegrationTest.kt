package mittag.core.infra.persistence

import mittag.core.domain.Player
import mittag.core.domain.PlayerId
import mittag.core.vocabulary.PlayerNameTakenException
import mittag.main.Application
import mittag.testsupport.PostgresBackedIntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import java.time.Instant
import java.util.UUID
import kotlin.test.assertFailsWith

/**
 * Integration test of the race path: the use case checks the name first, but two concurrent adds can both pass
 * that check. The database's unique name key must then surface as [PlayerNameTakenException] from the adapter.
 */
@SpringBootTest(classes = [Application::class])
class JpaPlayerRepositoryIntegrationTest(
    @Autowired private val springData: SpringDataPlayerRepository,
) : PostgresBackedIntegrationTest() {

    private val players = JpaPlayerRepository(springData)

    @Test
    fun `saving a second player under a name key already stored answers player name taken`() {
        val name = "Race ${UUID.randomUUID().toString().take(8)}"
        players.save(Player(PlayerId(UUID.randomUUID().toString()), name, Instant.now()))

        assertFailsWith<PlayerNameTakenException> {
            players.save(Player(PlayerId(UUID.randomUUID().toString()), name.uppercase(), Instant.now()))
        }
    }
}
