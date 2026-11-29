package mittag.core.domain

/**
 * Outbound port for password hashing and verification. The use cases reason about [hash] and
 * [matches] only; the algorithm (bcrypt) is an infra decision, made in `infra/security`.
 */
interface PasswordHasher {

    /** Returns a new hash of [rawPassword], salted afresh, so equal passwords yield different hashes. */
    fun hash(rawPassword: String): String

    fun matches(rawPassword: String, passwordHash: String): Boolean
}
