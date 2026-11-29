package mittag.core.domain

/**
 * Outbound port for password verification. The use cases reason about [matches] only; the
 * algorithm (bcrypt) is an infra decision, made in `infra/security`.
 */
interface PasswordHasher {

    fun matches(rawPassword: String, passwordHash: String): Boolean
}
