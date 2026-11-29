package mittag.core.application.usecase

import mittag.core.application.api.ListCircles
import mittag.core.domain.Account
import mittag.core.domain.AccountRole
import mittag.core.domain.Circle
import mittag.core.domain.CircleRepository
import mittag.core.vocabulary.ForbiddenException

/** Owner-only. Every Circle, sorted by name case-insensitively, whether or not the Owner is a Circle Admin there. */
class ListCirclesCommand(
    private val circles: CircleRepository,
) : ListCircles {

    override fun list(actor: Account): List<Circle> {
        if (actor.role != AccountRole.OWNER) {
            throw ForbiddenException("Only the Owner may list Circles")
        }
        return circles.findAll().sortedBy { it.name.lowercase() }
    }
}
