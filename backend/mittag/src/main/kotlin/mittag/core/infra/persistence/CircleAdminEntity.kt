package mittag.core.infra.persistence

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.Table
import java.io.Serializable
import java.time.Instant

/** The composite key of a [CircleAdminEntity]: one row per Circle and Account pair. */
data class CircleAdminKey(
    val circleId: String = "",
    val accountId: String = "",
) : Serializable

/** Persistence model for a Circle Admin row. Keyed by the (circle, account) pair. */
@Entity
@Table(name = "circle_admins")
@IdClass(CircleAdminKey::class)
class CircleAdminEntity(
    @Id
    val circleId: String,
    @Id
    val accountId: String,
    val createdAt: Instant,
)
