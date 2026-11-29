package mittag.core.infra.security

import auth.SessionAuthentication
import auth.SessionAuthenticationFilter
import auth.SessionAuthenticator
import auth.SessionCookieFactory
import jakarta.servlet.http.HttpServletRequest
import mittag.core.application.api.AuthenticateCircleSession
import mittag.core.domain.CIRCLE_SLUG_PATTERN
import mittag.core.domain.SharedLoginActor
import org.springframework.http.HttpMethod

/**
 * Turns a Circle's Shared Login cookie into a Spring Security authentication for requests to that Circle's
 * API. The cookie is chosen by the slug in the path, so a request only ever reads the cookie of the Circle it
 * addresses; a cookie of another Circle sent there unlocks nothing. Requests outside `/api/circles/<slug>` are
 * skipped, and so are the Circle's own login and logout, which read their cookie themselves.
 *
 * Authentication is kept when the account filter already authenticated the request, so an Account's access
 * wins over a Shared Login. Like its sibling, it never rejects on its own.
 */
class CircleSessionAuthenticationFilter(
    circleSessionCookies: CircleSessionCookies,
    authenticateCircleSession: AuthenticateCircleSession,
) : SessionAuthenticationFilter<SharedLoginActor>(
    { request -> circleSessionFor(request, circleSessionCookies) },
    SessionAuthenticator<SharedLoginActor> { token ->
        authenticateCircleSession.authenticate(token)?.let { SessionAuthentication(it.actor, it.renewed) }
    },
    CIRCLE_SESSION_AUTHORITY,
) {

    private companion object {
        val CIRCLE_PATH = Regex("^/api/circles/(${CIRCLE_SLUG_PATTERN.pattern})(/.*)?$")
        val LOGIN_AND_LOGOUT = setOf("/login", "/logout")

        fun circleSessionFor(
            request: HttpServletRequest,
            circleSessionCookies: CircleSessionCookies,
        ): SessionCookieFactory? {
            val match = CIRCLE_PATH.find(request.requestURI.removePrefix(request.contextPath)) ?: return null
            val (slug, rest) = match.destructured
            if (request.method == HttpMethod.POST.name() && rest in LOGIN_AND_LOGOUT) return null
            return circleSessionCookies.forSlug(slug)
        }
    }
}
