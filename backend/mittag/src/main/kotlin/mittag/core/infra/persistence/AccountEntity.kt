package mittag.core.infra.persistence

import mittag.core.domain.Account
import mittag.core.domain.AccountId
import mittag.core.domain.AccountRole
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/** Persistence model for [Account]. The domain entity stays framework-free. */
@Entity
@Table(name = "accounts")
class AccountEntity(
    @Id
    val id: String,
    val email: String,
    val passwordHash: String,
    val role: String,
    val createdAt: Instant,
) {
    fun toDomain(): Account = Account(
        id = AccountId(id),
        email = email,
        passwordHash = passwordHash,
        role = AccountRole.valueOf(role),
        createdAt = createdAt,
    )

    companion object {
        fun from(account: Account): AccountEntity = AccountEntity(
            id = account.id.value,
            email = account.email,
            passwordHash = account.passwordHash,
            role = account.role.name,
            createdAt = account.createdAt,
        )
    }
}
