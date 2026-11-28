package auth

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder

/**
 * Password hashing backed by bcrypt. Each call to [hash] uses a fresh random salt, so the
 * same password yields different hashes; [matches] verifies by re-hashing with the salt
 * embedded in the stored value.
 *
 * A plain class: the app wires it in its own configuration.
 */
class BcryptPasswordHasher(
    private val encoder: BCryptPasswordEncoder = BCryptPasswordEncoder(),
) {

    fun hash(rawPassword: String): String = requireNotNull(encoder.encode(rawPassword))

    fun matches(rawPassword: String, passwordHash: String): Boolean =
        encoder.matches(rawPassword, passwordHash)
}
