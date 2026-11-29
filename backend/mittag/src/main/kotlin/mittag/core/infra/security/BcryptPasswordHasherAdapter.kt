package mittag.core.infra.security

import auth.BcryptPasswordHasher
import mittag.core.domain.PasswordHasher

/** Driven adapter that exposes the shared bcrypt hasher behind mittag's [PasswordHasher] port. */
class BcryptPasswordHasherAdapter(
    private val hasher: BcryptPasswordHasher = BcryptPasswordHasher(),
) : PasswordHasher {

    override fun hash(rawPassword: String): String = hasher.hash(rawPassword)

    override fun matches(rawPassword: String, passwordHash: String): Boolean =
        hasher.matches(rawPassword, passwordHash)
}
