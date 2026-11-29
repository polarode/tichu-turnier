package mittag.core.application.usecase

import mittag.core.application.api.AuthenticateSession
import mittag.core.application.api.AuthenticatedSession
import mittag.core.domain.AccountRepository
import mittag.core.domain.AccountSessionRepository
import mittag.core.domain.SessionTokens
import java.time.Clock
import java.time.Duration

/**
 * Resolves a raw session token to its account for the API-wide guard, and slides the session.
 * When the last renewal is more than [renewAfter] old, the expiry is pushed to now plus
 * [sessionTtl] and the renewal is reported, so the filter re-issues the cookie. Within that
 * window the session is only read, so most requests do not write.
 */
class AuthenticateSessionCommand(
    private val sessions: AccountSessionRepository,
    private val accounts: AccountRepository,
    private val sessionTokens: SessionTokens,
    private val clock: Clock,
    private val sessionTtl: Duration,
    private val renewAfter: Duration,
) : AuthenticateSession {

    override fun authenticate(rawToken: String): AuthenticatedSession? {
        val now = clock.instant()
        val session = sessions.findByTokenHash(sessionTokens.hash(rawToken)) ?: return null
        if (session.isExpired(now)) return null
        val account = accounts.findById(session.accountId) ?: return null
        if (!session.renewedAt.plus(renewAfter).isBefore(now)) {
            return AuthenticatedSession(account = account, renewed = false)
        }
        sessions.save(session.copy(renewedAt = now, expiresAt = now.plus(sessionTtl)))
        return AuthenticatedSession(account = account, renewed = true)
    }
}
