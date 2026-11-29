package mittag.core.infra.persistence

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.Table
import java.io.Serializable

/** The composite key of a [CircleMembershipEntity]: one row per Circle and Player pair. */
data class CircleMembershipKey(
    val circleId: String = "",
    val playerId: String = "",
) : Serializable

/** Persistence model for a Circle Membership row. Keyed by the (circle, player) pair. */
@Entity
@Table(name = "circle_memberships")
@IdClass(CircleMembershipKey::class)
class CircleMembershipEntity(
    @Id
    val circleId: String,
    @Id
    val playerId: String,
)
