package mittag.core.application.usecase

import mittag.core.application.api.IssuedAccountSession
import mittag.core.domain.Account
import mittag.core.domain.AccountSession
import mittag.core.domain.AccountSessionRepository
import mittag.core.domain.SessionTokens
import java.time.Duration
import java.time.Instant

/**
 * Turns a known account into a persisted session and returns the raw token. Kept separate from
 * the use cases so every path that starts a session issues it the same way.
 */
class AccountSessionIssuer(
    private val sessions: AccountSessionRepository,
    private val sessionTokens: SessionTokens,
    private val sessionTtl: Duration,
) {

    fun issue(account: Account, now: Instant): IssuedAccountSession {
        val rawToken = sessionTokens.generate()
        sessions.save(
            AccountSession(
                tokenHash = sessionTokens.hash(rawToken),
                accountId = account.id,
                createdAt = now,
                renewedAt = now,
                expiresAt = now.plus(sessionTtl),
            ),
        )
        return IssuedAccountSession(account = account, token = rawToken)
    }
}
