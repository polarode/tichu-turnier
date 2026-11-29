package mittag.core.infra.persistence

import mittag.core.domain.CircleId
import mittag.core.domain.CircleSession
import mittag.core.domain.CircleSessionRepository
import java.time.Instant

/**
 * Driven adapter implementing [CircleSessionRepository] on Spring Data JPA and PostgreSQL.
 * Deletion of one session is find-then-delete, so it participates in the calling transaction and is
 * idempotent. Renewal is a bulk JPQL update, so it never re-inserts a revoked row the way a merge would.
 * Deleting by Circle and the expired sweep are bulk JPQL deletes.
 */
class JpaCircleSessionRepository(
    private val springData: SpringDataCircleSessionRepository,
) : CircleSessionRepository {

    override fun save(session: CircleSession): CircleSession =
        springData.save(CircleSessionEntity.from(session)).toDomain()

    override fun findByTokenHash(tokenHash: String): CircleSession? =
        springData.findByTokenHash(tokenHash)?.toDomain()

    override fun deleteByTokenHash(tokenHash: String) {
        springData.findByTokenHash(tokenHash)?.let { springData.delete(it) }
    }

    override fun renew(tokenHash: String, renewedAt: Instant, expiresAt: Instant): Boolean =
        springData.renew(tokenHash, renewedAt, expiresAt) > 0

    override fun deleteByCircle(circleId: CircleId) {
        springData.deleteByCircleId(circleId.value)
    }

    override fun deleteExpiredBefore(now: Instant) {
        springData.deleteExpiredBefore(now)
    }
}
