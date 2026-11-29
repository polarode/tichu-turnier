package mittag.core.infra.rest

import mittag.main.Application
import mittag.testsupport.PostgresBackedIntegrationTest
import jakarta.servlet.http.Cookie
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.util.UUID
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The configured Owner the real bootstrap creates at startup. */
private const val OWNER_EMAIL = "owner@example.com"
private const val OWNER_PASSWORD = "owner-secret-pw"

/** A bcrypt hash (cost 10) of [OWNER_PASSWORD], generated with spring-security-crypto. */
private const val OWNER_HASH = "\$2a\$10\$rnIATeBssUsbHpXcr2RCZugAW8epcZL1L1gWGNHnSem7juqS/ycDi"

private const val SESSION_COOKIE = "account_session"

/** 30 days in seconds, the session TTL from `app.auth.session-ttl` (P30D). */
private const val THIRTY_DAYS_SECONDS = 2_592_000

/**
 * Integration test: boots the real mittag context (security chain, bootstrap and
 * persistence wired through the `*Configuration` classes) against Testcontainers
 * PostgreSQL and drives the Owner's auth endpoints over MockMvc.
 *
 * Every login sends its own `X-Forwarded-For`, so the per-IP limiter (shared by the whole
 * cached context) never counts one test's failures against another.
 */
@SpringBootTest(
    classes = [Application::class],
    properties = [
        "app.auth.owner.email=$OWNER_EMAIL",
        "app.auth.owner.password-hash=$OWNER_HASH",
    ],
)
class AuthControllerIntegrationTest(
    @Autowired private val context: WebApplicationContext,
) : PostgresBackedIntegrationTest() {

    private val mockMvc: MockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply<DefaultMockMvcBuilder>(springSecurity())
        .build()

    private fun login(
        email: String = OWNER_EMAIL,
        password: String = OWNER_PASSWORD,
        ip: String = "client-${UUID.randomUUID()}",
        previous: Cookie? = null,
    ) = mockMvc.perform(
        post("/api/auth/login")
            .header("X-Forwarded-For", ip)
            .apply { previous?.let { cookie(it) } }
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"email":"$email","password":"$password"}"""),
    )

    private fun session(cookie: Cookie?) = mockMvc.perform(
        get("/api/auth/session").apply { cookie?.let { cookie(it) } },
    )

    private fun setCookie(result: MvcResult): String =
        result.response.getHeader(HttpHeaders.SET_COOKIE) ?: error("no Set-Cookie header on response")

    private fun cookieFrom(result: MvcResult): Cookie {
        val token = setCookie(result).substringAfter("$SESSION_COOKIE=").substringBefore(';')
        return Cookie(SESSION_COOKIE, token)
    }

    @Test
    fun `login with the configured owner returns the account and sets a session cookie`() {
        val result = login()
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").isNotEmpty)
            .andExpect(jsonPath("$.email").value(OWNER_EMAIL))
            .andExpect(jsonPath("$.role").value("OWNER"))
            .andReturn()

        val cookie = setCookie(result)
        assertTrue(cookie.startsWith("$SESSION_COOKIE="), "cookie is named account_session: $cookie")
        assertTrue(cookie.contains("HttpOnly"), "cookie is httpOnly: $cookie")
        assertTrue(cookie.contains("SameSite=Lax"), "cookie is SameSite=Lax: $cookie")
        assertTrue(cookie.contains("Path=/"), "cookie is on the whole site: $cookie")
        assertTrue(cookie.contains("Max-Age=$THIRTY_DAYS_SECONDS"), "cookie lasts 30 days: $cookie")
        assertFalse(
            result.response.contentAsString.contains(cookieFrom(result).value),
            "the raw token must not appear in the response body",
        )
    }

    @Test
    fun `session returns the owner for a valid session cookie`() {
        val cookie = cookieFrom(login().andReturn())

        session(cookie)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.email").value(OWNER_EMAIL))
            .andExpect(jsonPath("$.role").value("OWNER"))
    }

    @Test
    fun `session without a cookie answers 401 unauthenticated`() {
        session(null)
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
    }

    @Test
    fun `login with a wrong password answers 401 invalid credentials`() {
        login(password = "wrong-password")
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
    }

    @Test
    fun `login with an unknown email answers the same as a wrong password`() {
        login(email = "nobody@example.com")
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
    }

    @Test
    fun `six wrong passwords from one ip block the correct password for that ip only`() {
        val attackerIp = "client-${UUID.randomUUID()}"
        repeat(5) {
            login(password = "wrong-password", ip = attackerIp)
                .andExpect(status().isUnauthorized)
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
        }

        // Blocked: the correct password is refused before it is checked, and no session is issued.
        val blocked = login(ip = attackerIp)
            .andExpect(status().isTooManyRequests)
            .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"))
            .andReturn()
        assertTrue(
            blocked.response.getHeaders(HttpHeaders.SET_COOKIE).isEmpty(),
            "a blocked source must not be issued a session cookie",
        )

        // Another source still logs in: the limiter is per ip.
        login(ip = "client-${UUID.randomUUID()}").andExpect(status().isOk)
    }

    @Test
    fun `logout expires the cookie and ends the session`() {
        val cookie = cookieFrom(login().andReturn())

        val logout = mockMvc.perform(post("/api/auth/logout").cookie(cookie))
            .andExpect(status().isNoContent)
            .andReturn()

        val cleared = setCookie(logout)
        assertTrue(cleared.startsWith("$SESSION_COOKIE="), "logout answers with the session cookie: $cleared")
        assertTrue(cleared.contains("Max-Age=0"), "logout expires the cookie: $cleared")

        session(cookie).andExpect(status().isUnauthorized)
    }

    @Test
    fun `login while signed in replaces the session, so the old cookie stops working`() {
        val first = cookieFrom(login().andReturn())
        val second = cookieFrom(login(previous = first).andExpect(status().isOk).andReturn())

        session(first).andExpect(status().isUnauthorized)
        session(second).andExpect(status().isOk)
    }

    @Test
    fun `logout without a cookie is still no content`() {
        mockMvc.perform(post("/api/auth/logout"))
            .andExpect(status().isNoContent)
    }
}
