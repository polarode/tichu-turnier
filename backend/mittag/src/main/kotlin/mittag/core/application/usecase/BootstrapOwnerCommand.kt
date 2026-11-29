package mittag.core.application.usecase

import auth.isBcryptHash
import mittag.core.application.api.BootstrapOwner
import mittag.core.domain.Account
import mittag.core.domain.AccountId
import mittag.core.domain.AccountRepository
import mittag.core.domain.AccountRole
import mittag.core.domain.IdGenerator
import mittag.core.domain.normalizeEmail
import org.slf4j.LoggerFactory
import java.time.Clock

/**
 * Plain class implementing an inbound port, wired as a bean in a `*Configuration` class and
 * run once at startup. The Owner's credential comes from configuration as a pre-computed
 * bcrypt hash, so the bootstrap never handles a plaintext secret.
 *
 * The configured Owner is created when absent and converged when present: its hash is
 * replaced by the configured one, and it is saved only when that changes. Owners that an
 * earlier configuration named are left alone and stay Owners.
 *
 * A configured hash that is not well-formed bcrypt is operator error (a deployment tool most
 * likely interpolated the `$` characters). Writing it would lock the Owner out of a working
 * credential, so startup fails with an [IllegalStateException] before any repository call,
 * and the message never echoes the configured value.
 */
class BootstrapOwnerCommand(
    private val accounts: AccountRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
    private val ownerEmail: String,
    private val ownerPasswordHash: String,
) : BootstrapOwner {

    private val log = LoggerFactory.getLogger(BootstrapOwnerCommand::class.java)

    override fun ensureOwner(): Account? {
        val email = normalizeEmail(ownerEmail)
        if (email.isEmpty() || ownerPasswordHash.isBlank()) {
            log.warn("owner bootstrap skipped: OWNER_EMAIL / OWNER_PASSWORD_HASH not set")
            return null
        }
        check(isBcryptHash(ownerPasswordHash)) {
            "app.auth.owner.password-hash (OWNER_PASSWORD_HASH) must be a bcrypt hash. A '\$' may have been " +
                "interpolated by the deployment environment; mark the variable as literal or double each '\$' " +
                "as '\$\$'."
        }

        val existing = accounts.findByEmail(email)
        if (existing != null) {
            val converged = existing.copy(passwordHash = ownerPasswordHash, role = AccountRole.OWNER)
            return if (converged == existing) existing else accounts.save(converged)
        }

        return accounts.save(
            Account(
                id = AccountId(idGenerator.newId()),
                email = email,
                passwordHash = ownerPasswordHash,
                role = AccountRole.OWNER,
                createdAt = clock.instant(),
            ),
        )
    }
}
