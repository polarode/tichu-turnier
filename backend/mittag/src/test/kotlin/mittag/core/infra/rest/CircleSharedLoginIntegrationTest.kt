package mittag.core.infra.rest

import jakarta.servlet.http.Cookie
import mittag.core.domain.CircleRepository
import mittag.core.domain.CircleSession
import mittag.core.domain.CircleSessionRepository
import mittag.core.domain.SessionTokens
import mittag.main.Application
import mittag.testsupport.CIRCLE_SESSION_COOKIE
import mittag.testsupport.OWNER_EMAIL_PROPERTY
import mittag.testsupport.OWNER_HASH_PROPERTY
import mittag.testsupport.PostgresBackedIntegrationTest
import mittag.testsupport.circleSession
import mittag.testsupport.loginToCircle
import mittag.testsupport.ownerSession
import mittag.testsupport.setCookieHeader
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.assertTrue

/** A password the Circle use cases accept (8 to 72 characters). */
private const val PASSWORD = "correct horse"

/** 180 days in seconds, the Circle session TTL from `app.auth.circle-session-ttl` (P180D). */
private const val ONE_HUNDRED_EIGHTY_DAYS_SECONDS = 15_552_000

/**
 * Integration test: boots the real mittag context against Testcontainers PostgreSQL and drives the
 * Shared Login endpoints over MockMvc. The Circles are created as the configured Owner; the logins
 * themselves are anonymous, as they are for a guest at the table. Every login sends its own
 * `X-Forwarded-For`, so the per-IP limiter never counts one test against another.
 */
@SpringBootTest(
    classes = [Application::class],
    properties = [OWNER_EMAIL_PROPERTY, OWNER_HASH_PROPERTY],
)
class CircleSharedLoginIntegrationTest(
    @Autowired private val context: WebApplicationContext,
    @Autowired private val circles: CircleRepository,
    @Autowired private val circleSessions: CircleSessionRepository,
    @Autowired private val sessionTokens: SessionTokens,
) : PostgresBackedIntegrationTest() {

    private val mockMvc: MockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply<DefaultMockMvcBuilder>(springSecurity())
        .build()

    private val owner: Cookie by lazy { mockMvc.ownerSession() }

    private fun uniqueSlug(): String = "c-${UUID.randomUUID().toString().take(12)}"

    private fun createCircle(slug: String, password: String = PASSWORD): ResultActions =
        mockMvc.perform(
            post("/api/circles")
                .cookie(owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Lunch Crew","slug":"$slug","password":"$password"}"""),
        ).andExpect(status().isCreated)

    private fun login(slug: String, password: String = PASSWORD, ip: String = "client-${UUID.randomUUID()}") =
        mockMvc.loginToCircle(slug, password, ip = ip)

    private fun logout(slug: String, cookie: Cookie?): ResultActions =
        mockMvc.perform(post("/api/circles/$slug/logout").apply { cookie?.let { cookie(it) } })

    @Test
    fun `the right password answers 200 with the circle in shared login access and sets the circle cookie`() {
        val slug = uniqueSlug()
        createCircle(slug)

        val result = login(slug)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.slug").value(slug))
            .andExpect(jsonPath("$.name").value("Lunch Crew"))
            .andExpect(jsonPath("$.access").value("SHARED_LOGIN"))
            .andReturn()

        val cookie = result.setCookieHeader()
        assertTrue(cookie.startsWith("$CIRCLE_SESSION_COOKIE="), "cookie is named circle_session: $cookie")
        assertTrue(cookie.contains("Path=/api/circles/$slug"), "cookie is limited to the circle: $cookie")
        assertTrue(cookie.contains("Max-Age=$ONE_HUNDRED_EIGHTY_DAYS_SECONDS"), "cookie lasts 180 days: $cookie")
        assertTrue(cookie.contains("HttpOnly"), "cookie is httpOnly: $cookie")
        assertTrue(cookie.contains("SameSite=Lax"), "cookie is SameSite=Lax: $cookie")
    }

    @Test
    fun `a wrong password answers 401 invalid credentials`() {
        val slug = uniqueSlug()
        createCircle(slug)

        login(slug, password = "wrong password")
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
    }

    @Test
    fun `logging in to an unknown slug answers 404 not found`() {
        login(uniqueSlug())
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
    }

    @Test
    fun `twenty wrong passwords from one ip block the right password from that ip with 429`() {
        val slug = uniqueSlug()
        createCircle(slug)
        val attackerIp = "client-${UUID.randomUUID()}"
        repeat(20) {
            login(slug, password = "wrong password", ip = attackerIp)
                .andExpect(status().isUnauthorized)
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
        }

        login(slug, ip = attackerIp)
            .andExpect(status().isTooManyRequests)
            .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"))
    }

    @Test
    fun `logout expires the circle cookie on the same path and ends the session`() {
        val slug = uniqueSlug()
        createCircle(slug)
        val cookie = mockMvc.circleSession(slug, PASSWORD)

        val cleared = logout(slug, cookie)
            .andExpect(status().isNoContent)
            .andReturn()
            .setCookieHeader()

        assertTrue(cleared.startsWith("$CIRCLE_SESSION_COOKIE="), "logout answers with the circle cookie: $cleared")
        assertTrue(cleared.contains("Path=/api/circles/$slug"), "logout expires it on the same path: $cleared")
        assertTrue(cleared.contains("Max-Age=0"), "logout expires the cookie: $cleared")
    }

    @Test
    fun `logout answers 204 without a cookie and for an unknown slug`() {
        logout(uniqueSlug(), cookie = null).andExpect(status().isNoContent)
        logout(uniqueSlug(), cookie = Cookie(CIRCLE_SESSION_COOKIE, "not-a-token")).andExpect(status().isNoContent)
    }

    private fun viewCircle(slug: String, cookie: Cookie?): ResultActions =
        mockMvc.perform(get("/api/circles/$slug").apply { cookie?.let { cookie(it) } })

    private fun renameCircle(slug: String, cookie: Cookie?): ResultActions =
        mockMvc.perform(
            patch("/api/circles/$slug")
                .apply { cookie?.let { cookie(it) } }
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Renamed Crew"}"""),
        )

    private fun setSharedLogin(slug: String, cookie: Cookie?): ResultActions =
        mockMvc.perform(
            put("/api/circles/$slug/shared-login")
                .apply { cookie?.let { cookie(it) } }
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"password":"new password"}"""),
        )

    @Test
    fun `an unknown slug answers 404 not found even without any session`() {
        viewCircle(uniqueSlug(), cookie = null)
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
    }

    @Test
    fun `a known slug without a session answers 401 unauthenticated`() {
        val slug = uniqueSlug()
        createCircle(slug)

        viewCircle(slug, cookie = null)
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
    }

    @Test
    fun `a shared login session of the circle reads the circle with shared login access`() {
        val slug = uniqueSlug()
        createCircle(slug)
        val cookie = mockMvc.circleSession(slug, PASSWORD)

        viewCircle(slug, cookie)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").isNotEmpty)
            .andExpect(jsonPath("$.slug").value(slug))
            .andExpect(jsonPath("$.name").value("Lunch Crew"))
            .andExpect(jsonPath("$.access").value("SHARED_LOGIN"))
    }

    @Test
    fun `a circle session of one circle sent to another circle's path answers 403 forbidden`() {
        val slug = uniqueSlug()
        val otherSlug = uniqueSlug()
        createCircle(slug)
        createCircle(otherSlug)
        val cookieOfSlug = mockMvc.circleSession(slug, PASSWORD)

        viewCircle(otherSlug, cookieOfSlug)
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
    }

    @Test
    fun `an account session and a circle session together read the circle with the owner access`() {
        val slug = uniqueSlug()
        createCircle(slug)
        val circleCookie = mockMvc.circleSession(slug, PASSWORD)

        mockMvc.perform(get("/api/circles/$slug").cookie(owner, circleCookie))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.access").value("OWNER"))
    }

    @Test
    fun `an unknown circle token is treated as no session`() {
        val slug = uniqueSlug()
        createCircle(slug)

        viewCircle(slug, Cookie(CIRCLE_SESSION_COOKIE, "not-a-token"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
    }

    @Test
    fun `an expired circle token is treated as no session`() {
        val slug = uniqueSlug()
        createCircle(slug)
        val circleId = circles.findBySlug(slug)!!.id
        val rawToken = sessionTokens.generate()
        val now = Instant.now()
        circleSessions.save(
            CircleSession(
                tokenHash = sessionTokens.hash(rawToken),
                circleId = circleId,
                createdAt = now.minus(Duration.ofDays(200)),
                renewedAt = now.minus(Duration.ofDays(200)),
                expiresAt = now.minusSeconds(1),
            ),
        )

        viewCircle(slug, Cookie(CIRCLE_SESSION_COOKIE, rawToken))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
    }

    @Test
    fun `a shared login cannot rename the circle, answering 403 forbidden`() {
        val slug = uniqueSlug()
        createCircle(slug)
        val cookie = mockMvc.circleSession(slug, PASSWORD)

        renameCircle(slug, cookie)
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
    }

    @Test
    fun `a shared login cannot rotate the password, answering 403 forbidden`() {
        val slug = uniqueSlug()
        createCircle(slug)
        val cookie = mockMvc.circleSession(slug, PASSWORD)

        setSharedLogin(slug, cookie)
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
    }

    @Test
    fun `renaming and rotating the password without any session answer 401 unauthenticated`() {
        val slug = uniqueSlug()
        createCircle(slug)

        renameCircle(slug, cookie = null)
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
        setSharedLogin(slug, cookie = null)
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
    }

    @Test
    fun `a shared login cannot list the circles, which stays owner only`() {
        val slug = uniqueSlug()
        createCircle(slug)
        val cookie = mockMvc.circleSession(slug, PASSWORD)

        mockMvc.perform(get("/api/circles").cookie(cookie))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
    }

    @Test
    fun `rotating the password revokes the circle's old shared login session and keeps another circle's`() {
        val slug = uniqueSlug()
        val otherSlug = uniqueSlug()
        createCircle(slug)
        createCircle(otherSlug)
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val otherCookie = mockMvc.circleSession(otherSlug, PASSWORD)

        setSharedLogin(slug, owner).andExpect(status().isNoContent)

        viewCircle(slug, cookie)
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
        viewCircle(otherSlug, otherCookie).andExpect(status().isOk)
        login(slug, password = "new password").andExpect(status().isOk)
    }

    @Test
    fun `one browser holds two circles' sessions, and leaving one leaves the other working`() {
        val slug = uniqueSlug()
        val otherSlug = uniqueSlug()
        createCircle(slug)
        createCircle(otherSlug)
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val otherCookie = mockMvc.circleSession(otherSlug, PASSWORD)

        viewCircle(slug, cookie).andExpect(status().isOk)
        viewCircle(otherSlug, otherCookie).andExpect(status().isOk)

        logout(slug, cookie).andExpect(status().isNoContent)

        viewCircle(slug, cookie)
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
        viewCircle(otherSlug, otherCookie).andExpect(status().isOk)
    }
}
