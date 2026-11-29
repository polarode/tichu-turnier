package mittag.core.application.usecase

import mittag.core.application.api.SetSharedLoginPassword
import mittag.core.domain.Account
import mittag.core.domain.CircleRepository
import mittag.core.domain.PasswordHasher
import mittag.core.vocabulary.NotFoundException

/**
 * The Owner or the Circle's Circle Admin. Validates the password, then replaces its hash; the name
 * and slug are kept.
 */
class SetSharedLoginPasswordCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val passwordHasher: PasswordHasher,
) : SetSharedLoginPassword {

    override fun set(actor: Account, slug: String, password: String) {
        val circle = circles.findBySlug(slug)
            ?: throw NotFoundException("No Circle with slug '$slug'")
        policy.require(actor, circle)
        CircleInputValidator.password(password)
        circles.save(circle.copy(sharedLoginPasswordHash = passwordHasher.hash(password)))
    }
}
