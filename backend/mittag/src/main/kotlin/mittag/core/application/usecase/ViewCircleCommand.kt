package mittag.core.application.usecase

import mittag.core.application.api.CircleView
import mittag.core.application.api.ViewCircle
import mittag.core.domain.Account
import mittag.core.domain.CircleRepository
import mittag.core.vocabulary.NotFoundException

/** Any Account that reaches the Circle as Owner or Circle Admin. An unknown slug is checked before access. */
class ViewCircleCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
) : ViewCircle {

    override fun view(actor: Account, slug: String): CircleView {
        val circle = circles.findBySlug(slug)
            ?: throw NotFoundException("No Circle with slug '$slug'")
        val access = policy.require(actor, circle)
        return CircleView(circle, access)
    }
}
