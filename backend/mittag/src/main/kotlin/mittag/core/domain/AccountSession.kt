package mittag.core.domain

import java.time.Instant

/**
 * A login session of an [Account]. Only the digest of the opaque token is stored; the raw
 * token lives in the account's httpOnly cookie and is never recoverable from storage.
 * [renewedAt] records when the expiry was last set: the login, then each sliding renewal.
 */
data class AccountSession(
    val tokenHash: String,
    val accountId: AccountId,
    val createdAt: Instant,
    val renewedAt: Instant,
    val expiresAt: Instant,
) {
    fun isExpired(now: Instant): Boolean = !expiresAt.isAfter(now)
}

/** Outbound port: persistence for [AccountSession]. Implemented in `infra/persistence`. */
interface AccountSessionRepository {

    fun save(session: AccountSession): AccountSession

    fun findByTokenHash(tokenHash: String): AccountSession?

    fun deleteByTokenHash(tokenHash: String)

    /** Bulk-deletes every session whose expiry has passed; part of the periodic sweep. */
    fun deleteExpiredBefore(now: Instant)
}
