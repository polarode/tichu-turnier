package turnier.infra.rest

import turnier.main.Application
import turnier.testsupport.PostgresBackedIntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.client.RestTestClient

/**
 * Android reads the web app manifest to install the app. The type comes from the
 * servlet container's mime mappings, which MockMvc does not use, so this boots a real
 * server.
 */
@SpringBootTest(
    classes = [Application::class],
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
)
@AutoConfigureRestTestClient
class WebManifestServingIntegrationTest(
    @Autowired private val restTestClient: RestTestClient,
) : PostgresBackedIntegrationTest() {

    @Test
    fun `web app manifest is served as application manifest json`() {
        restTestClient.get().uri("/manifest.webmanifest")
            .exchange()
            .expectStatus().isOk
            .expectHeader().contentTypeCompatibleWith(MediaType("application", "manifest+json"))
    }
}
