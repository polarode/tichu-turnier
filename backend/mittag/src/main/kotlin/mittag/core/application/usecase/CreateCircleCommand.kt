package mittag.core.application.usecase

import mittag.core.application.api.CreateCircle
import mittag.core.domain.Account
import mittag.core.domain.AccountRole
import mittag.core.domain.Circle
import mittag.core.domain.CircleAdminRepository
import mittag.core.domain.CircleId
import mittag.core.domain.CircleRepository
import mittag.core.domain.IdGenerator
import mittag.core.domain.PasswordHasher
import mittag.core.vocabulary.ForbiddenException
import mittag.core.vocabulary.SlugTakenException
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Owner-only. Validates the input, refuses a slug that is already taken, stores the Circle with its
 * password as a hash and makes the creator its Circle Admin, in that order.
 *
 * Transactional, so a failure cannot leave a Circle without its Circle Admin row.
 */
@Transactional
class CreateCircleCommand(
    private val circles: CircleRepository,
    private val circleAdmins: CircleAdminRepository,
    private val passwordHasher: PasswordHasher,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) : CreateCircle {

    override fun create(actor: Account, request: CreateCircle.CreateCircleRequest): Circle {
        if (actor.role != AccountRole.OWNER) {
            throw ForbiddenException("Only the Owner may create a Circle")
        }
        val name = CircleInputValidator.name(request.name)
        CircleInputValidator.slug(request.slug)
        CircleInputValidator.password(request.password)
        if (circles.existsBySlug(request.slug)) {
            throw SlugTakenException("A Circle with slug '${request.slug}' already exists")
        }

        val circle = circles.save(
            Circle(
                id = CircleId(idGenerator.newId()),
                slug = request.slug,
                name = name,
                sharedLoginPasswordHash = passwordHasher.hash(request.password),
                createdAt = clock.instant(),
            ),
        )
        circleAdmins.add(circle.id, actor.id)
        return circle
    }
}
