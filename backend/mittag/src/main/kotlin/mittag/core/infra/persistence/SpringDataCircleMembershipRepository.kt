package mittag.core.infra.persistence

import org.springframework.data.jpa.repository.JpaRepository

/**
 * Spring Data repository for [CircleMembershipEntity]. Implementation detail of the JPA adapter; the
 * application-facing port is [mittag.core.domain.CircleMembershipRepository].
 */
interface SpringDataCircleMembershipRepository : JpaRepository<CircleMembershipEntity, CircleMembershipKey>
