package turnier.application.usecase

import turnier.application.api.AuthenticateSession
import turnier.application.api.AuthenticatedAdmin
import turnier.domain.AdminSessionRepository
import turnier.domain.AdminUserRepository
import turnier.domain.SessionTokens
import turnier.vocabulary.UnauthenticatedException
import java.time.Clock

/**
 * Resolves a raw session token to its admin for the API-wide guard. Read-only by
 * design: unlike refresh it never mutates the session, so a single token can
 * authenticate many requests until logout/expiry.
 */
class AuthenticateSessionQuery(
    private val sessions: AdminSessionRepository,
    private val adminUsers: AdminUserRepository,
    private val sessionTokens: SessionTokens,
    private val clock: Clock,
) : AuthenticateSession {

    override fun authenticate(rawToken: String): AuthenticatedAdmin {
        val session = sessions.findByTokenHash(sessionTokens.hash(rawToken))
            ?: throw unauthenticated()
        if (session.isExpired(clock.instant())) {
            throw unauthenticated()
        }
        val user = adminUsers.findById(session.adminUserId) ?: throw unauthenticated()
        // Status is re-read on every request, so disabling an admin kills the live
        // session on its very next call rather than only at the next login.
        if (!user.isActive()) throw unauthenticated()
        return AuthenticatedAdmin(adminUserId = user.id, email = user.email, role = user.role)
    }

    private fun unauthenticated() = UnauthenticatedException("Session is invalid or has expired")
}
