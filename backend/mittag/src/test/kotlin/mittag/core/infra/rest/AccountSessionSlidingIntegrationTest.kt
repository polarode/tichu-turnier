package mittag.core.infra.rest

import mittag.core.domain.AccountSessionRepository
import mittag.core.domain.SessionTokens
import mittag.core.infra.persistence.ExpiredSessionSweeper
import mittag.main.Application
import mittag.testsupport.PostgresBackedIntegrationTest
import jakarta.servlet.http.Cookie
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val OWNER_EMAIL = "owner@example.com"
private const val OWNER_PASSWORD = "owner-secret-pw"

/** A bcrypt hash (cost 10) of [OWNER_PASSWORD], generated with spring-security-crypto. */
private const val OWNER_HASH = "\$2a\$10\$rnIATeBssUsbHpXcr2RCZugAW8epcZL1L1gWGNHnSem7juqS/ycDi"

private const val SESSION_COOKIE = "account_session"

/** 30 days in seconds, the session TTL from `app.auth.session-ttl` (P30D). */
private const val THIRTY_DAYS_SECONDS = 2_592_000

/** A fixed start so every window below is computed from one known instant. */
private val START: Instant = Instant.parse("2026-01-01T12:00:00Z")

/**
 * Integration test for sliding renewal and the expired-session sweep of Owner sessions. The
 * whole context runs on a [MutableClock] (a `@Primary` [Clock] bean), so the test moves time
 * forward instead of sleeping. The sweep interval is set to a year, so the scheduler never fires
 * during a test; the sweep is called directly through its bean.
 */
@Import(AccountSessionSlidingIntegrationTest.ClockConfiguration::class)
@SpringBootTest(
    classes = [Application::class],
    properties = [
        "app.auth.owner.email=$OWNER_EMAIL",
        "app.auth.owner.password-hash=$OWNER_HASH",
        "app.auth.sweep-interval-ms=31536000000",
    ],
)
class AccountSessionSlidingIntegrationTest(
    @Autowired private val context: WebApplicationContext,
    @Autowired private val clock: MutableClock,
    @Autowired private val sweeper: ExpiredSessionSweeper,
    @Autowired private val sessions: AccountSessionRepository,
    @Autowired private val sessionTokens: SessionTokens,
) : PostgresBackedIntegrationTest() {

    private val mockMvc: MockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply<DefaultMockMvcBuilder>(springSecurity())
        .build()

    @BeforeEach
    fun resetClock() {
        clock.now = START
    }

    private fun login(): MvcResult = mockMvc.perform(
        post("/api/auth/login")
            .header("X-Forwarded-For", "client-${UUID.randomUUID()}")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"email":"$OWNER_EMAIL","password":"$OWNER_PASSWORD"}"""),
    ).andExpect(status().isOk).andReturn()

    private fun session(cookie: Cookie) = mockMvc.perform(get("/api/auth/session").cookie(cookie))

    private fun setCookie(result: MvcResult): String =
        result.response.getHeader(HttpHeaders.SET_COOKIE) ?: error("no Set-Cookie header on response")

    private fun tokenOf(setCookie: String): String =
        setCookie.substringAfter("$SESSION_COOKIE=").substringBefore(';')

    private fun loginCookie(): Cookie = Cookie(SESSION_COOKIE, tokenOf(setCookie(login())))

    private fun advance(duration: Duration) {
        clock.now = clock.now.plus(duration)
    }

    @Test
    fun `a session used within 24 hours of its last renewal is not re-issued`() {
        val cookie = loginCookie()

        advance(Duration.ofHours(23))
        val result = session(cookie)
            .andExpect(status().isOk)
            .andReturn()

        assertTrue(
            result.response.getHeaders(HttpHeaders.SET_COOKIE).isEmpty(),
            "no renewal inside the 24 hour window, so no Set-Cookie",
        )
    }

    @Test
    fun `a session used more than 24 hours after its last renewal is re-issued with the same token and a fresh 30 day lifetime`() {
        val cookie = loginCookie()

        advance(Duration.ofHours(25))
        val renewed = session(cookie)
            .andExpect(status().isOk)
            .andReturn()

        val reissued = setCookie(renewed)
        assertTrue(reissued.startsWith("$SESSION_COOKIE="), "the renewal re-issues account_session: $reissued")
        assertEquals(cookie.value, tokenOf(reissued), "the renewal keeps the same token")
        assertTrue(reissued.contains("Max-Age=$THIRTY_DAYS_SECONDS"), "the renewed cookie lasts 30 days: $reissued")
    }

    @Test
    fun `a renewed session survives past its original expiry and stays valid for 30 days after the renewal`() {
        val cookie = loginCookie()

        advance(Duration.ofHours(25))
        session(cookie).andExpect(status().isOk)

        // Past the original expiry (login + 30 days), still inside the renewed one (renewal + 30 days).
        advance(Duration.ofDays(29))
        session(cookie).andExpect(status().isOk)
    }

    @Test
    fun `a session not used for 30 days answers 401`() {
        val cookie = loginCookie()

        advance(Duration.ofDays(30))
        session(cookie).andExpect(status().isUnauthorized)
    }

    @Test
    fun `the sweep removes expired owner sessions and keeps live ones, and is safe to re-run`() {
        val expiredCookie = loginCookie()
        advance(Duration.ofDays(10))
        val liveCookie = loginCookie()

        // Login + 30 days has passed for the first session only.
        advance(Duration.ofDays(21))
        session(expiredCookie).andExpect(status().isUnauthorized)
        session(liveCookie).andExpect(status().isOk)

        sweeper.sweep()
        sweeper.sweep() // re-run is safe

        assertNull(
            sessions.findByTokenHash(sessionTokens.hash(expiredCookie.value)),
            "the expired session is removed",
        )
        assertNotNull(
            sessions.findByTokenHash(sessionTokens.hash(liveCookie.value)),
            "the live session survives",
        )
    }

    @Test
    fun `logout after the renewal window answers with only the expired cookie and does not renew`() {
        val cookie = loginCookie()

        advance(Duration.ofHours(25))
        val logout = mockMvc.perform(post("/api/auth/logout").cookie(cookie))
            .andExpect(status().isNoContent)
            .andReturn()

        val setCookies = logout.response.getHeaders(HttpHeaders.SET_COOKIE)
        assertEquals(1, setCookies.size, "logout sends exactly one Set-Cookie: $setCookies")
        assertTrue(
            setCookies.single().startsWith("$SESSION_COOKIE=") && setCookies.single().contains("Max-Age=0"),
            "the one Set-Cookie expires account_session: ${setCookies.single()}",
        )
    }

    @TestConfiguration
    class ClockConfiguration {

        @Bean
        @Primary
        fun mutableClock(): MutableClock = MutableClock(START)
    }
}

/** A [Clock] the test moves forward, so windows and expiry are exercised without sleeping. */
class MutableClock(var now: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): Clock = this
    override fun instant(): Instant = now
}
