package mittag.core.infra.persistence

import mittag.core.domain.CircleMembership
import mittag.core.domain.CircleMembershipRepository

/** Driven adapter implementing [CircleMembershipRepository] on Spring Data JPA and PostgreSQL. */
class JpaCircleMembershipRepository(
    private val springData: SpringDataCircleMembershipRepository,
) : CircleMembershipRepository {

    override fun save(membership: CircleMembership): CircleMembership {
        springData.saveAndFlush(
            CircleMembershipEntity(
                circleId = membership.circleId.value,
                playerId = membership.playerId.value,
            ),
        )
        return membership
    }
}
