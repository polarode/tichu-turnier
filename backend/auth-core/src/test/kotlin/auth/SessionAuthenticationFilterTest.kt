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
        val filter = TestFilter(authenticator = { token -> if (token == VALID_TOKEN) PRINCIPAL else null })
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
            PRINCIPAL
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
        val filter = TestFilter(authenticator = { PRINCIPAL })

        filter.doFilter(requestWithCookie(VALID_TOKEN), MockHttpServletResponse(), MockFilterChain())

        assertEquals("someone-else", currentAuthentication()?.principal)
    }

    @Test
    fun `overridden shouldAuthenticate replaces an existing authentication`() {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken("someone-else", null, emptyList())
        val filter = TestFilter(authenticator = { PRINCIPAL }, alwaysAuthenticate = true)

        filter.doFilter(requestWithCookie(VALID_TOKEN), MockHttpServletResponse(), MockFilterChain())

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
        val PRINCIPAL = Principal("alice")
    }
}
