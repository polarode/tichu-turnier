package auth

import jakarta.servlet.http.Cookie
import jakarta.servlet.http.HttpServletRequest
import org.springframework.mock.web.MockFilterChain
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.context.SecurityContextHolder
import java.time.Duration
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionAuthenticationFilterTest {

    private val cookies = SessionCookieFactory(cookieName = "session", secure = false, ttl = Duration.ofHours(1))

    @AfterTest
    fun clearSecurityContext() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `valid token sets the principal and the authority on the security context`() {
        val filter = TestFilter(authenticator = { token ->
            if (token == VALID_TOKEN) SessionAuthentication(PRINCIPAL) else null
        })
        val chain = MockFilterChain()

        filter.doFilter(requestWithCookie(VALID_TOKEN), MockHttpServletResponse(), chain)

        val authentication = currentAuthentication()
        assertNotNull(authentication)
        assertEquals(PRINCIPAL, authentication.principal)
        assertNull(authentication.credentials)
        assertEquals(listOf(AUTHORITY), authentication.authorities.map { it.authority })
        assertNotNull(chain.request)
    }

    @Test
    fun `invalid token leaves the security context empty and the chain continues`() {
        val filter = TestFilter(authenticator = { null })
        val chain = MockFilterChain()

        filter.doFilter(requestWithCookie("stale"), MockHttpServletResponse(), chain)

        assertNull(currentAuthentication())
        assertNotNull(chain.request)
    }

    @Test
    fun `missing cookie leaves the security context empty without consulting the authenticator`() {
        var consulted = false
        val filter = TestFilter(authenticator = {
            consulted = true
            SessionAuthentication(PRINCIPAL)
        })
        val chain = MockFilterChain()

        filter.doFilter(MockHttpServletRequest(), MockHttpServletResponse(), chain)

        assertNull(currentAuthentication())
        assertTrue(!consulted)
        assertNotNull(chain.request)
    }

    @Test
    fun `default hook skips a request that already has an authentication`() {
        val existing = UsernamePasswordAuthenticationToken("someone-else", null, emptyList())
        SecurityContextHolder.getContext().authentication = existing
        val filter = TestFilter(authenticator = { SessionAuthentication(PRINCIPAL) })

        filter.doFilter(requestWithCookie(VALID_TOKEN), MockHttpServletResponse(), MockFilterChain())

        assertEquals("someone-else", currentAuthentication()?.principal)
    }

    @Test
    fun `overridden shouldAuthenticate replaces an existing authentication`() {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken("someone-else", null, emptyList())
        val filter = TestFilter(authenticator = { SessionAuthentication(PRINCIPAL) }, alwaysAuthenticate = true)

        filter.doFilter(requestWithCookie(VALID_TOKEN), MockHttpServletResponse(), MockFilterChain())

        assertEquals(PRINCIPAL, currentAuthentication()?.principal)
    }

    @Test
    fun `renewed authentication re-issues the session cookie with the token and the factory max-age`() {
        val filter = TestFilter(authenticator = { SessionAuthentication(PRINCIPAL, renewed = true) })
        val response = MockHttpServletResponse()

        filter.doFilter(requestWithCookie(VALID_TOKEN), response, MockFilterChain())

        val setCookies = response.getHeaders(SET_COOKIE)
        assertEquals(1, setCookies.size)
        assertTrue(setCookies.single().toString().startsWith("session=valid-token;"))
        assertTrue(setCookies.single().toString().contains("Max-Age=3600"))
        assertEquals(PRINCIPAL, currentAuthentication()?.principal)
    }

    @Test
    fun `non-renewed authentication sets the principal and adds no cookie`() {
        val filter = TestFilter(authenticator = { SessionAuthentication(PRINCIPAL) })
        val response = MockHttpServletResponse()

        filter.doFilter(requestWithCookie(VALID_TOKEN), response, MockFilterChain())

        assertTrue(response.getHeaders(SET_COOKIE).isEmpty())
        assertEquals(PRINCIPAL, currentAuthentication()?.principal)
    }

    private fun requestWithCookie(token: String): MockHttpServletRequest =
        MockHttpServletRequest().apply { setCookies(Cookie("session", token)) }

    private fun currentAuthentication(): Authentication? = SecurityContextHolder.getContext().authentication

    private class TestFilter(
        authenticator: SessionAuthenticator<Principal>,
        private val alwaysAuthenticate: Boolean = false,
    ) : SessionAuthenticationFilter<Principal>(
        sessionCookie = SessionCookieFactory(cookieName = "session", secure = false, ttl = Duration.ofHours(1)),
        authenticator = authenticator,
        authority = AUTHORITY,
    ) {
        override fun shouldAuthenticate(request: HttpServletRequest): Boolean =
            if (alwaysAuthenticate) true else super.shouldAuthenticate(request)
    }

    private data class Principal(val name: String)

    private companion object {
        const val VALID_TOKEN = "valid-token"
        const val AUTHORITY = "ROLE_TEST"
        const val SET_COOKIE = "Set-Cookie"
        val PRINCIPAL = Principal("alice")
    }
}
