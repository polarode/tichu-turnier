package mittag.main

import mittag.testsupport.PostgresBackedIntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.web.servlet.client.RestTestClient

/**
 * Boots the mittag application against Testcontainers PostgreSQL and checks that
 * the context starts and the readiness endpoint reports UP under /api.
 */
@SpringBootTest(
    classes = [Application::class],
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
)
@AutoConfigureRestTestClient
class ApplicationContextIntegrationTest : PostgresBackedIntegrationTest() {

    @Autowired
    lateinit var restTestClient: RestTestClient

    @Test
    fun `health answers 200 with status UP`() {
        restTestClient.get().uri("/api/health")
            .exchange()
            .expectStatus().isOk
            .expectBody()
            .jsonPath("$.status").isEqualTo("UP")
    }

    @Test
    fun `health is not served outside the api namespace`() {
        restTestClient.get().uri("/health")
            .exchange()
            .expectStatus().isNotFound
    }
}
