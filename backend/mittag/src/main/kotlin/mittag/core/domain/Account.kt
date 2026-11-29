package mittag.core.domain

import java.time.Instant

/**
 * A login of the deployment. Framework-free: the password is held only as an opaque hash
 * (bcrypt, produced outside the domain), never as plaintext.
 *
 * Only [AccountRole.OWNER] exists so far. An Owner comes from configuration, never from an
 * invite, so no endpoint can create or promote one.
 */
data class Account(
    val id: AccountId,
    val email: String,
    val passwordHash: String,
    val role: AccountRole,
    val createdAt: Instant,
) : Actor

/** A typed id keeps domain signatures explicit and avoids passing bare strings around. */
@JvmInline
value class AccountId(val value: String)

/** Authority level of an [Account]. */
enum class AccountRole {
    OWNER,
}

/**
 * Accounts are matched case-insensitively and stored normalized, so every lookup and write
 * funnels through this one function: the owner bootstrap and later logins cannot drift apart.
 */
fun normalizeEmail(raw: String): String = raw.trim().lowercase()
