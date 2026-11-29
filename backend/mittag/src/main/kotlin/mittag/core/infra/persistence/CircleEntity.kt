package mittag.core.infra.persistence

import mittag.core.domain.Circle
import mittag.core.domain.CircleId
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/** Persistence model for [Circle]. The domain entity stays framework-free. */
@Entity
@Table(name = "circles")
class CircleEntity(
    @Id
    val id: String,
    val slug: String,
    val name: String,
    val sharedLoginPasswordHash: String,
    val createdAt: Instant,
) {
    fun toDomain(): Circle = Circle(
        id = CircleId(id),
        slug = slug,
        name = name,
        sharedLoginPasswordHash = sharedLoginPasswordHash,
        createdAt = createdAt,
    )

    companion object {
        fun from(circle: Circle): CircleEntity = CircleEntity(
            id = circle.id.value,
            slug = circle.slug,
            name = circle.name,
            sharedLoginPasswordHash = circle.sharedLoginPasswordHash,
            createdAt = circle.createdAt,
        )
    }
}
