package mittag.core.infra.persistence

import org.springframework.data.jpa.repository.JpaRepository

/**
 * Spring Data repository for [CircleAdminEntity]. Implementation detail of the JPA adapter; the
 * application-facing port is [mittag.core.domain.CircleAdminRepository].
 */
interface SpringDataCircleAdminRepository : JpaRepository<CircleAdminEntity, CircleAdminKey> {

    fun existsByCircleIdAndAccountId(circleId: String, accountId: String): Boolean
}
