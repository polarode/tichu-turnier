package mittag.core.infra.persistence

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

/**
 * Spring Data repository for [CircleSessionEntity]. Implementation detail of the JPA adapter; the
 * application-facing port is [mittag.core.domain.CircleSessionRepository].
 */
interface SpringDataCircleSessionRepository : JpaRepository<CircleSessionEntity, String> {

    fun findByTokenHash(tokenHash: String): CircleSessionEntity?

    /** Slides one session; returns the number of rows updated, 0 when the session is gone. */
    @Transactional
    @Modifying
    @Query("UPDATE CircleSessionEntity s SET s.renewedAt = :renewedAt, s.expiresAt = :expiresAt WHERE s.tokenHash = :tokenHash")
    fun renew(
        @Param("tokenHash") tokenHash: String,
        @Param("renewedAt") renewedAt: Instant,
        @Param("expiresAt") expiresAt: Instant,
    ): Int

    /** Bulk delete of one Circle's sessions; idempotent. */
    @Transactional
    @Modifying
    @Query("DELETE FROM CircleSessionEntity s WHERE s.circleId = :circleId")
    fun deleteByCircleId(@Param("circleId") circleId: String)

    /** Bulk delete of expired rows; idempotent, safe to run concurrently. */
    @Transactional
    @Modifying
    @Query("DELETE FROM CircleSessionEntity s WHERE s.expiresAt < :now")
    fun deleteExpiredBefore(@Param("now") now: Instant)
}
