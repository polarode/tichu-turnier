package turnier.application.usecase

import turnier.application.api.IssuedSession
import turnier.domain.AdminSession
import turnier.domain.AdminSessionRepository
import turnier.domain.AdminUser
import turnier.domain.IdGenerator
import turnier.domain.SessionId
import turnier.domain.SessionTokens
import java.time.Duration
import java.time.Instant

/**
 * Shared collaborator that turns a known admin into a persisted session and returns
 * the raw token plus its expiry. Kept separate from the use cases so that login and
 * refresh issue sessions through exactly the same path.
 */
class AdminSessionIssuer(
    private val sessions: AdminSessionRepository,
    private val sessionTokens: SessionTokens,
    private val idGenerator: IdGenerator,
    private val sessionTtl: Duration,
) {

    fun issue(user: AdminUser, now: Instant): IssuedSession {
        val rawToken = sessionTokens.generate()
        val session = AdminSession(
            id = SessionId(idGenerator.newId()),
            adminUserId = user.id,
            tokenHash = sessionTokens.hash(rawToken),
            createdAt = now,
            expiresAt = now.plus(sessionTtl),
        )
        sessions.save(session)
        return IssuedSession(
            adminUserId = user.id,
            email = user.email,
            role = user.role,
            token = rawToken,
            expiresAt = session.expiresAt,
        )
    }
}
