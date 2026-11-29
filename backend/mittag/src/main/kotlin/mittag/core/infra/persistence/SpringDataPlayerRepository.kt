package mittag.core.infra.persistence

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

/**
 * Spring Data repository for [PlayerEntity]. Implementation detail of the JPA adapter; the
 * application-facing port is [mittag.core.domain.PlayerRepository].
 */
interface SpringDataPlayerRepository : JpaRepository<PlayerEntity, String> {

    fun existsByNameKey(nameKey: String): Boolean

    /** The Players with a Circle Membership in the given Circle, joined through the membership rows. */
    @Query("select p from PlayerEntity p, CircleMembershipEntity m where m.playerId = p.id and m.circleId = :circleId")
    fun findByCircleId(@Param("circleId") circleId: String): List<PlayerEntity>
}
