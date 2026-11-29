package mittag.core.application.usecase

import mittag.core.application.api.LogoutFromCircle
import mittag.core.domain.CircleSessionRepository
import mittag.core.domain.SessionTokens

/**
 * Deletes the Shared Login session behind the presented token. Idempotent: a missing or already deleted
 * session is not an error, because logging out always ends in a clean, unauthenticated state.
 */
class LogoutFromCircleCommand(
    private val sessions: CircleSessionRepository,
    private val sessionTokens: SessionTokens,
) : LogoutFromCircle {

    override fun logout(rawToken: String) {
        sessions.deleteByTokenHash(sessionTokens.hash(rawToken))
    }
}
