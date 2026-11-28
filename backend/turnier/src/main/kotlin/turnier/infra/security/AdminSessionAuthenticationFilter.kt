package turnier.infra.security

import auth.SessionAuthenticationFilter
import auth.SessionCookieFactory
import turnier.application.api.AuthenticateSession
import turnier.application.api.AuthenticatedAdmin

/**
 * Turns the admin session cookie into a Spring Security authentication before the
 * authorization decision runs. Runs for every request (cheap: only hashes and looks up
 * the cookie when one is present) and never rejects on its own — an absent or invalid
 * cookie simply leaves the request unauthenticated, so the filter chain's entry point
 * produces the RFC 7807 401. This is the server-side guard: it lives in the security
 * chain, not in any controller, so no endpoint can forget it.
 *
 * The shared [SessionAuthenticationFilter] keeps the default hook: a request that already
 * carries an authentication is left alone.
 */
class AdminSessionAuthenticationFilter(
    sessionCookie: SessionCookieFactory,
    authenticateSession: AuthenticateSession,
) : SessionAuthenticationFilter<AuthenticatedAdmin>(
    sessionCookie,
    unauthenticatedAsNull(authenticateSession::authenticate),
    ADMIN_SESSION_AUTHORITY,
)
