package mittag.core.infra.persistence

import org.springframework.data.jpa.repository.JpaRepository

/**
 * Spring Data repository for [CircleEntity]. Implementation detail of the JPA adapter; the
 * application-facing port is [mittag.core.domain.CircleRepository].
 */
interface SpringDataCircleRepository : JpaRepository<CircleEntity, String> {

    fun findBySlug(slug: String): CircleEntity?

    fun existsBySlug(slug: String): Boolean
}
