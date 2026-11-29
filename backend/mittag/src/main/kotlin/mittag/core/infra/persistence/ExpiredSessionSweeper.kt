package mittag.core.infra.persistence

import mittag.core.domain.AccountSessionRepository
import org.springframework.scheduling.annotation.Scheduled
import java.time.Clock

/**
 * Hourly, idempotent sweep of expired account sessions: bulk-deletes `account_sessions` rows whose
 * `expires_at` has passed, so the table does not grow without bound. The delete is bulk JPQL
 * (no entity hydration), which makes it safe to run concurrently on every instance; a re-run
 * with zero rows is harmless.
 *
 * Backed by the `expires_at` index created with the session table. Timing is configurable via
 * `app.auth.sweep-interval-ms`; the default is hourly.
 */
class ExpiredSessionSweeper(
    private val accountSessions: AccountSessionRepository,
    private val clock: Clock,
) {

    @Scheduled(fixedDelayString = "\${app.auth.sweep-interval-ms:3600000}")
    fun sweep() {
        accountSessions.deleteExpiredBefore(clock.instant())
    }
}
