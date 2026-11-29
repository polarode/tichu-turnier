package mittag.core.infra.persistence

import mittag.core.domain.AccountSession
import mittag.core.domain.AccountSessionRepository
import java.time.Instant

/**
 * Driven adapter implementing [AccountSessionRepository] on Spring Data JPA and PostgreSQL.
 * Deletion is find-then-delete, so it participates in the calling transaction and is idempotent.
 */
class JpaAccountSessionRepository(
    private val springData: SpringDataAccountSessionRepository,
) : AccountSessionRepository {

    override fun save(session: AccountSession): AccountSession =
        springData.save(AccountSessionEntity.from(session)).toDomain()

    override fun findByTokenHash(tokenHash: String): AccountSession? =
        springData.findByTokenHash(tokenHash)?.toDomain()

    override fun deleteByTokenHash(tokenHash: String) {
        springData.findByTokenHash(tokenHash)?.let { springData.delete(it) }
    }

    override fun deleteExpiredBefore(now: Instant) {
        springData.deleteExpiredBefore(now)
    }
}
