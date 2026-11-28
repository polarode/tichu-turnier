package turnier.infra.security

import auth.SessionAuthenticationFilter
import auth.SessionCookieFactory
import turnier.application.api.AuthenticateTeamSession
import turnier.application.api.AuthenticatedTeam
import jakarta.servlet.http.HttpServletRequest

/**
 * Turns the team session cookie into a Spring Security authentication before the
 * authorization decision runs, but only for the team's own endpoint subtree:
 * a request outside `/api/team/` is never touched, so an established admin
 * authentication survives.
 *
 * Within `/api/team/`, a present team cookie wins over an already-established
 * authentication: one browser is routinely both organizer and team member, and
 * the admin filter runs first. The admin principal alone (no team cookie) is left
 * in place, so the authorization rules reject it with 403 as designed. An invalid
 * team cookie cannot downgrade an otherwise established authentication either.
 */
class TeamSessionAuthenticationFilter(
    sessionCookie: SessionCookieFactory,
    authenticateTeamSession: AuthenticateTeamSession,
) : SessionAuthenticationFilter<AuthenticatedTeam>(
    sessionCookie,
    unauthenticatedAsNull(authenticateTeamSession::authenticate),
    TEAM_SESSION_AUTHORITY,
) {

    private companion object {
        /** The team principal is only ever consulted for the team's own subtree. */
        private const val TEAM_ENDPOINT_PREFIX = "/api/team/"
    }

    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        val uri = request.requestURI ?: return true
        return !uri.startsWith(TEAM_ENDPOINT_PREFIX)
    }

    /** Always considered, replacing any admin authentication when a team cookie is valid. */
    override fun shouldAuthenticate(request: HttpServletRequest): Boolean = true
}
