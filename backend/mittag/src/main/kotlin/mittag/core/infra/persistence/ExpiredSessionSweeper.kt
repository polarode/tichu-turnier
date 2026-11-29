package mittag.core.infra.persistence

import mittag.core.domain.AccountSessionRepository
import mittag.core.domain.CircleSessionRepository
import org.springframework.scheduling.annotation.Scheduled
import java.time.Clock

/**
 * Hourly, idempotent sweep of expired sessions: bulk-deletes `account_sessions` and `circle_sessions`
 * rows whose `expires_at` has passed, so the tables do not grow without bound. The deletes are bulk JPQL
 * (no entity hydration), which makes them safe to run concurrently on every instance; a re-run with
 * zero rows is harmless.
 *
 * Both tables are backed by an `expires_at` index. Timing is configurable via
 * `app.auth.sweep-interval-ms`; the default is hourly.
 */
class ExpiredSessionSweeper(
    private val accountSessions: AccountSessionRepository,
    private val circleSessions: CircleSessionRepository,
    private val clock: Clock,
) {

    @Scheduled(fixedDelayString = "\${app.auth.sweep-interval-ms:3600000}")
    fun sweep() {
        val now = clock.instant()
        accountSessions.deleteExpiredBefore(now)
        circleSessions.deleteExpiredBefore(now)
    }
}
