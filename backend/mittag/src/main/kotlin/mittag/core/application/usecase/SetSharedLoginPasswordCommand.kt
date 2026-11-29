package mittag.core.application.usecase

import mittag.core.application.api.SetSharedLoginPassword
import mittag.core.domain.Account
import mittag.core.domain.CircleRepository
import mittag.core.domain.CircleSessionRepository
import mittag.core.domain.PasswordHasher
import mittag.core.vocabulary.NotFoundException
import org.springframework.transaction.annotation.Transactional

/**
 * The Owner or the Circle's Circle Admin. Validates the password, then replaces its hash; the name
 * and slug are kept. Then revokes every Shared Login session of the Circle, so the old password stops
 * unlocking anything at once. Other Circles' sessions are untouched.
 *
 * Transactional, so the new hash and the revocation land together or not at all.
 */
@Transactional
class SetSharedLoginPasswordCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val passwordHasher: PasswordHasher,
    private val circleSessions: CircleSessionRepository,
) : SetSharedLoginPassword {

    override fun set(actor: Account, slug: String, password: String) {
        val circle = circles.findBySlug(slug)
            ?: throw NotFoundException("No Circle with slug '$slug'")
        policy.require(actor, circle)
        CircleInputValidator.password(password)
        circles.save(circle.copy(sharedLoginPasswordHash = passwordHasher.hash(password)))
        circleSessions.deleteByCircle(circle.id)
    }
}
