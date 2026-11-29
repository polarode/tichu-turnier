package mittag.core.infra.rest

import jakarta.servlet.http.Cookie
import mittag.core.domain.CircleRepository
import mittag.core.domain.CircleSessionRepository
import mittag.core.domain.SessionTokens
import mittag.core.infra.persistence.ExpiredSessionSweeper
import mittag.main.Application
import mittag.testsupport.CIRCLE_SESSION_COOKIE
import mittag.testsupport.OWNER_EMAIL_PROPERTY
import mittag.testsupport.OWNER_HASH_PROPERTY
import mittag.testsupport.PostgresBackedIntegrationTest
import mittag.testsupport.circleSession
import mittag.testsupport.loginToCircle
import mittag.testsupport.ownerSession
import mittag.testsupport.setCookieHeader
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A password the Circle use cases accept (8 to 72 characters). */
private const val PASSWORD = "correct horse"

/** 180 days in seconds, the Circle session TTL from `app.auth.circle-session-ttl` (P180D). */
private const val ONE_HUNDRED_EIGHTY_DAYS_SECONDS = 15_552_000

/** A fixed start so every window below is computed from one known instant. */
private val START: Instant = Instant.parse("2026-01-01T12:00:00Z")

/**
 * Integration test for sliding renewal and the expired-session sweep of Shared Login sessions. The whole
 * context runs on a [MutableClock] (a `@Primary` [java.time.Clock] bean), so the test moves time forward
 * instead of sleeping. The sweep interval is set to a year, so the scheduler never fires during a test;
 * the sweep is called directly through its bean.
 */
@Import(CircleSessionSlidingIntegrationTest.ClockConfiguration::class)
@SpringBootTest(
    classes = [Application::class],
    properties = [
        OWNER_EMAIL_PROPERTY,
        OWNER_HASH_PROPERTY,
        "app.auth.sweep-interval-ms=31536000000",
    ],
)
class CircleSessionSlidingIntegrationTest(
    @Autowired private val context: WebApplicationContext,
    @Autowired private val clock: MutableClock,
    @Autowired private val sweeper: ExpiredSessionSweeper,
    @Autowired private val circles: CircleRepository,
    @Autowired private val circleSessions: CircleSessionRepository,
    @Autowired private val sessionTokens: SessionTokens,
) : PostgresBackedIntegrationTest() {

    private val mockMvc: MockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply<DefaultMockMvcBuilder>(springSecurity())
        .build()

    private val owner: Cookie by lazy { mockMvc.ownerSession() }

    @BeforeEach
    fun resetClock() {
        clock.now = START
    }

    private fun uniqueSlug(): String = "c-${UUID.randomUUID().toString().take(12)}"

    private fun createCircle(slug: String) {
        mockMvc.perform(
            post("/api/circles")
                .cookie(owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Lunch Crew","slug":"$slug","password":"$PASSWORD"}"""),
        ).andExpect(status().isCreated)
    }

    private fun viewCircle(slug: String, cookie: Cookie) =
        mockMvc.perform(get("/api/circles/$slug").cookie(cookie))

    private fun advance(duration: Duration) {
        clock.now = clock.now.plus(duration)
    }

    @Test
    fun `a shared login session used within 24 hours of its last renewal is not re-issued`() {
        val slug = uniqueSlug()
        createCircle(slug)
        val cookie = mockMvc.circleSession(slug, PASSWORD)

        advance(Duration.ofHours(23))
        val result = viewCircle(slug, cookie)
            .andExpect(status().isOk)
            .andReturn()

        assertTrue(
            result.response.getHeaders(HttpHeaders.SET_COOKIE).isEmpty(),
            "no renewal inside the 24 hour window, so no Set-Cookie",
        )
    }

    @Test
    fun `a shared login session used more than 24 hours after its last renewal is re-issued on the circle path with a fresh 180 day lifetime`() {
        val slug = uniqueSlug()
        createCircle(slug)
        val cookie = mockMvc.circleSession(slug, PASSWORD)

        advance(Duration.ofHours(25))
        val renewed = viewCircle(slug, cookie)
            .andExpect(status().isOk)
            .andReturn()

        val reissued = renewed.setCookieHeader()
        assertTrue(reissued.startsWith("$CIRCLE_SESSION_COOKIE="), "the renewal re-issues circle_session: $reissued")
        assertEquals(cookie.value, reissued.substringAfter("$CIRCLE_SESSION_COOKIE=").substringBefore(';'), "the renewal keeps the same token")
        assertTrue(reissued.contains("Path=/api/circles/$slug"), "the renewed cookie stays on the circle path: $reissued")
        assertTrue(
            reissued.contains("Max-Age=$ONE_HUNDRED_EIGHTY_DAYS_SECONDS"),
            "the renewed cookie lasts 180 days: $reissued",
        )
    }

    @Test
    fun `a renewed shared login session outlives its original expiry`() {
        val slug = uniqueSlug()
        createCircle(slug)
        val cookie = mockMvc.circleSession(slug, PASSWORD)

        advance(Duration.ofHours(25))
        viewCircle(slug, cookie).andExpect(status().isOk)

        // Past the original expiry (login + 180 days), still inside the renewed one (renewal + 180 days).
        advance(Duration.ofDays(179))
        viewCircle(slug, cookie).andExpect(status().isOk)
    }

    @Test
    fun `an expired shared login session answers 401 and the sweep removes its row`() {
        val slug = uniqueSlug()
        createCircle(slug)
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val tokenHash = sessionTokens.hash(cookie.value)

        advance(Duration.ofDays(181))
        viewCircle(slug, cookie)
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
        assertNotNull(circleSessions.findByTokenHash(tokenHash), "the row is still there before the sweep")

        sweeper.sweep()

        assertNull(circleSessions.findByTokenHash(tokenHash), "the sweep removes the expired row")
    }

    @Test
    fun `the sweep keeps a live shared login session`() {
        val slug = uniqueSlug()
        createCircle(slug)
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val tokenHash = sessionTokens.hash(cookie.value)

        advance(Duration.ofDays(10))
        sweeper.sweep()

        assertNotNull(circleSessions.findByTokenHash(tokenHash), "a live session survives the sweep")
    }

    @TestConfiguration
    class ClockConfiguration {

        @Bean
        @Primary
        fun mutableClock(): MutableClock = MutableClock(START)
    }
}
