package mittag.core.domain

/** Outbound port: persistence for [Account]. Implemented in `infra/persistence`. */
interface AccountRepository {

    fun save(account: Account): Account

    fun findById(id: AccountId): Account?

    /** Emails are normalized by the use cases before lookup, so the match is exact. */
    fun findByEmail(email: String): Account?
}
