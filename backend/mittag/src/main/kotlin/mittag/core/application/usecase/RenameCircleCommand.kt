package mittag.core.application.usecase

import mittag.core.application.api.RenameCircle
import mittag.core.domain.Account
import mittag.core.domain.Circle
import mittag.core.domain.CircleRepository

/**
 * The Owner or the Circle's Circle Admin. The name is trimmed and checked; it is not unique, so
 * another Circle may already have it. The slug and the password hash are kept.
 */
class RenameCircleCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
) : RenameCircle {

    override fun rename(actor: Account, slug: String, name: String): Circle {
        val circle = policy.circleFor(circles, actor, slug)
        return circles.save(circle.copy(name = CircleInputValidator.name(name)))
    }
}
