package mittag.core.application.usecase

import mittag.core.application.api.AuthenticateCircleSession
import mittag.core.application.api.AuthenticatedCircleSession
import mittag.core.domain.CircleSessionRepository
import mittag.core.domain.SessionTokens
import mittag.core.domain.SharedLoginActor
import java.time.Clock
import java.time.Duration

/**
 * Resolves a raw Shared Login token to its Circle for the API-wide guard, and slides the session. When the last
 * renewal is more than [renewAfter] old, the expiry is pushed to now plus [sessionTtl] and the renewal is
 * reported, so the filter re-issues the cookie. Within that window the session is only read. A session revoked
 * between the lookup and the renewal stays revoked: the renewal finds no row and the request is unauthenticated.
 */
class AuthenticateCircleSessionCommand(
    private val sessions: CircleSessionRepository,
    private val sessionTokens: SessionTokens,
    private val clock: Clock,
    private val sessionTtl: Duration,
    private val renewAfter: Duration,
) : AuthenticateCircleSession {

    override fun authenticate(rawToken: String): AuthenticatedCircleSession? {
        val now = clock.instant()
        val session = sessions.findByTokenHash(sessionTokens.hash(rawToken)) ?: return null
        if (session.isExpired(now)) return null
        val actor = SharedLoginActor(session.circleId)
        if (!session.renewedAt.plus(renewAfter).isBefore(now)) {
            return AuthenticatedCircleSession(actor = actor, renewed = false)
        }
        if (!sessions.renew(session.tokenHash, renewedAt = now, expiresAt = now.plus(sessionTtl))) return null
        return AuthenticatedCircleSession(actor = actor, renewed = true)
    }
}
