package mittag.core.infra.persistence

import org.springframework.data.jpa.repository.JpaRepository

/**
 * Spring Data repository for [AccountEntity]. Implementation detail of the JPA adapter; the
 * application-facing port is [mittag.core.domain.AccountRepository].
 */
interface SpringDataAccountRepository : JpaRepository<AccountEntity, String> {

    fun findByEmail(email: String): AccountEntity?
}
