package mittag.core.infra.security

import auth.SessionAuthentication
import auth.SessionAuthenticationFilter
import auth.SessionAuthenticator
import auth.SessionCookieFactory
import mittag.core.application.api.AuthenticateSession
import jakarta.servlet.http.HttpServletRequest
import mittag.core.domain.Account
import org.springframework.http.HttpMethod

/**
 * Turns the account session cookie into a Spring Security authentication before the authorization
 * decision runs. It never rejects on its own: an absent or invalid cookie leaves the request
 * unauthenticated, and the chain's entry point answers with the 401 ProblemDetail.
 *
 * Logout is skipped: it reads the cookie itself and must answer with only the expired cookie, so
 * a session that is due for renewal is not slid forward on the way out.
 */
class AccountSessionAuthenticationFilter(
    sessionCookie: SessionCookieFactory,
    authenticateSession: AuthenticateSession,
) : SessionAuthenticationFilter<Account>(
    sessionCookie,
    SessionAuthenticator<Account> { token ->
        authenticateSession.authenticate(token)?.let { SessionAuthentication(it.account, it.renewed) }
    },
    ACCOUNT_SESSION_AUTHORITY,
) {

    override fun shouldAuthenticate(request: HttpServletRequest): Boolean =
        !(request.method == HttpMethod.POST.name() && request.requestURI.removePrefix(request.contextPath) == LOGOUT_PATH)

    private companion object {
        const val LOGOUT_PATH = "/api/auth/logout"
    }
}
