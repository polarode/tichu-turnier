package mittag.core.application.usecase

import mittag.core.application.api.CircleView
import mittag.core.application.api.ViewCircle
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.vocabulary.NotFoundException
import mittag.core.vocabulary.UnauthenticatedException

/**
 * Any actor that reaches the Circle: an Account as Owner or Circle Admin, or the Circle's own Shared Login.
 * An unknown slug is answered first, as not found, even without an actor; a known slug without an actor is
 * unauthenticated.
 */
class ViewCircleCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
) : ViewCircle {

    override fun view(actor: Actor?, slug: String): CircleView {
        val circle = circles.findBySlug(slug)
            ?: throw NotFoundException("No Circle with slug '$slug'")
        if (actor == null) throw UnauthenticatedException("Authentication required")
        val access = policy.require(actor, circle)
        return CircleView(circle, access)
    }
}
