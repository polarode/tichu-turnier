package mittag.core.infra.persistence

import mittag.core.domain.AccountId
import mittag.core.domain.AccountSession
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * Persistence model for [AccountSession]. Keyed by the token digest, so only the digest is
 * ever stored; the raw token exists solely in the client's cookie.
 */
@Entity
@Table(name = "account_sessions")
class AccountSessionEntity(
    @Id
    val tokenHash: String,
    val accountId: String,
    val createdAt: Instant,
    val renewedAt: Instant,
    val expiresAt: Instant,
) {
    fun toDomain(): AccountSession = AccountSession(
        tokenHash = tokenHash,
        accountId = AccountId(accountId),
        createdAt = createdAt,
        renewedAt = renewedAt,
        expiresAt = expiresAt,
    )

    companion object {
        fun from(session: AccountSession): AccountSessionEntity = AccountSessionEntity(
            tokenHash = session.tokenHash,
            accountId = session.accountId.value,
            createdAt = session.createdAt,
            renewedAt = session.renewedAt,
            expiresAt = session.expiresAt,
        )
    }
}
