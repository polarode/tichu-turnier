package mittag.core.infra.persistence

import org.springframework.data.jpa.repository.JpaRepository

/**
 * Spring Data repository for [PlayEntity]. Implementation detail of the JPA adapter; the application-facing port
 * is [mittag.core.domain.PlayRepository].
 */
interface SpringDataPlayRepository : JpaRepository<PlayEntity, String>
