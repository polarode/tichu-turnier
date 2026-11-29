package mittag.core.infra.persistence

import mittag.core.domain.Player
import mittag.core.domain.PlayerId
import mittag.core.domain.playerNameKey
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * Persistence model for [Player]. The domain entity stays framework-free. [nameKey] is derived from the name by
 * the domain function, so the stored key and the name the use cases check can never drift apart.
 */
@Entity
@Table(name = "players")
class PlayerEntity(
    @Id
    val id: String,
    val name: String,
    val nameKey: String,
    val createdAt: Instant,
) {
    fun toDomain(): Player = Player(
        id = PlayerId(id),
        name = name,
        createdAt = createdAt,
    )

    companion object {
        fun from(player: Player): PlayerEntity = PlayerEntity(
            id = player.id.value,
            name = player.name,
            nameKey = playerNameKey(player.name),
            createdAt = player.createdAt,
        )
    }
}
