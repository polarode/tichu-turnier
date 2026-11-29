package mittag.core.infra.persistence

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

/**
 * Spring Data repository for [AccountSessionEntity]. Implementation detail of the JPA adapter;
 * the application-facing port is [mittag.core.domain.AccountSessionRepository].
 */
interface SpringDataAccountSessionRepository : JpaRepository<AccountSessionEntity, String> {

    fun findByTokenHash(tokenHash: String): AccountSessionEntity?

    /** Bulk delete of expired rows; idempotent, safe to run concurrently. */
    @Transactional
    @Modifying
    @Query("DELETE FROM AccountSessionEntity s WHERE s.expiresAt < :now")
    fun deleteExpiredBefore(@Param("now") now: Instant)
}
