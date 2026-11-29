package mittag.core.infra.persistence

import mittag.core.domain.CircleId
import mittag.core.domain.CircleSession
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * Persistence model for [CircleSession]. Keyed by the token digest, so only the digest is ever
 * stored; the raw token exists solely in the client's cookie.
 */
@Entity
@Table(name = "circle_sessions")
class CircleSessionEntity(
    @Id
    val tokenHash: String,
    val circleId: String,
    val createdAt: Instant,
    val renewedAt: Instant,
    val expiresAt: Instant,
) {
    fun toDomain(): CircleSession = CircleSession(
        tokenHash = tokenHash,
        circleId = CircleId(circleId),
        createdAt = createdAt,
        renewedAt = renewedAt,
        expiresAt = expiresAt,
    )

    companion object {
        fun from(session: CircleSession): CircleSessionEntity = CircleSessionEntity(
            tokenHash = session.tokenHash,
            circleId = session.circleId.value,
            createdAt = session.createdAt,
            renewedAt = session.renewedAt,
            expiresAt = session.expiresAt,
        )
    }
}
