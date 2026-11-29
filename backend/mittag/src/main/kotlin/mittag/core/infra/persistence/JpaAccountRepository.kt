package mittag.core.infra.persistence

import mittag.core.domain.Account
import mittag.core.domain.AccountId
import mittag.core.domain.AccountRepository

/** Driven adapter implementing [AccountRepository] on Spring Data JPA and PostgreSQL. */
class JpaAccountRepository(
    private val springData: SpringDataAccountRepository,
) : AccountRepository {

    override fun save(account: Account): Account = springData.save(AccountEntity.from(account)).toDomain()

    override fun findById(id: AccountId): Account? =
        springData.findById(id.value).map { it.toDomain() }.orElse(null)

    override fun findByEmail(email: String): Account? =
        springData.findByEmail(email)?.toDomain()
}
