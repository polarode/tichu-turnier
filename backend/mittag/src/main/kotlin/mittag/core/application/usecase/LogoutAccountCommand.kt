package mittag.core.application.usecase

import mittag.core.application.api.LogoutAccount
import mittag.core.domain.AccountSessionRepository
import mittag.core.domain.SessionTokens

/**
 * Deletes the session behind the presented token. Idempotent: a missing or already deleted
 * session is not an error, because logging out always ends in a clean, unauthenticated state.
 */
class LogoutAccountCommand(
    private val sessions: AccountSessionRepository,
    private val sessionTokens: SessionTokens,
) : LogoutAccount {

    override fun logout(rawToken: String) {
        sessions.deleteByTokenHash(sessionTokens.hash(rawToken))
    }
}
