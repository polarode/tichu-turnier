package auth

import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.http.ResponseCookie
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionCookieFactoryTest {

    private val factory = SessionCookieFactory(
        cookieName = "session",
        secure = true,
        ttl = Duration.ofHours(12),
    )

    @Test
    fun `session cookie carries the token with the configured name and lifetime`() {
        val cookie = factory.session("token-value")

        assertEquals("session", cookie.name)
        assertEquals("token-value", cookie.value)
        assertEquals(Duration.ofHours(12), cookie.maxAge)
    }

    @Test
    fun `session cookie is httpOnly, Lax, path root and secure when configured`() {
        val cookie = factory.session("token-value")

        assertTrue(cookie.isHttpOnly)
        assertTrue(cookie.isSecure)
        assertEquals("Lax", cookie.sameSite)
        assertEquals("/", cookie.path)
    }

    @Test
    fun `session cookie is not secure when the factory is not configured secure`() {
        val insecure = SessionCookieFactory(cookieName = "session", secure = false, ttl = Duration.ofHours(1))

        assertFalse(insecure.session("token-value").isSecure)
    }

    @Test
    fun `expired cookie has the same name, an empty value and zero max-age`() {
        val cookie: ResponseCookie = factory.expired()

        assertEquals("session", cookie.name)
        assertEquals("", cookie.value)
        assertEquals(Duration.ZERO, cookie.maxAge)
    }

    @Test
    fun `session and expired cookies carry the configured path when one is given`() {
        val scoped = SessionCookieFactory(
            cookieName = "circle_session",
            secure = true,
            ttl = Duration.ofDays(180),
            path = "/api/circles/lunch",
        )

        assertEquals("/api/circles/lunch", scoped.session("token-value").path)
        assertTrue(scoped.session("token-value").toString().contains("Path=/api/circles/lunch"))
        assertEquals("/api/circles/lunch", scoped.expired().path)
        assertTrue(scoped.expired().toString().contains("Path=/api/circles/lunch"))
        assertTrue(scoped.expired().toString().contains("Max-Age=0"))
    }

    @Test
    fun `cookies default to path root when no path is given`() {
        assertTrue(factory.session("token-value").toString().contains("Path=/;"))
        assertEquals("/", factory.expired().path)
    }

    @Test
    fun `read returns the session cookie value from the request`() {
        val request = MockHttpServletRequest().apply {
            setCookies(jakarta.servlet.http.Cookie("other", "x"), jakarta.servlet.http.Cookie("session", "token-value"))
        }

        assertEquals("token-value", factory.read(request))
    }

    @Test
    fun `read returns null when the session cookie is absent`() {
        assertNull(factory.read(MockHttpServletRequest()))
    }
}
