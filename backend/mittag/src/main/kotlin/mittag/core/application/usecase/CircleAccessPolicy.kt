package mittag.core.application.usecase

import mittag.core.domain.Account
import mittag.core.domain.AccountId
import mittag.core.domain.AccountRole
import mittag.core.domain.Actor
import mittag.core.domain.Circle
import mittag.core.domain.CircleAccess
import mittag.core.domain.CircleAdminRepository
import mittag.core.domain.CircleRepository
import mittag.core.domain.SharedLoginActor
import mittag.core.vocabulary.ForbiddenException
import mittag.core.vocabulary.NotFoundException

/**
 * The rule that decides what an Account may do in a Circle. The Owner reaches every Circle, and
 * shows as [CircleAccess.OWNER] even where it is also a Circle Admin. Otherwise a Circle Admin row
 * for that Circle gives [CircleAccess.CIRCLE_ADMIN]. Anyone else gets null.
 *
 * Takes the Owner flag rather than the Account, so the non-Owner cases can be tested without a
 * second role. A Shared Login actor gets [CircleAccess.SHARED_LOGIN] for its own Circle only.
 */
class CircleAccessPolicy(
    private val circleAdmins: CircleAdminRepository,
) {

    fun accessOf(actorId: AccountId, isOwner: Boolean, circle: Circle): CircleAccess? = when {
        isOwner -> CircleAccess.OWNER
        circleAdmins.isAdmin(circle.id, actorId) -> CircleAccess.CIRCLE_ADMIN
        else -> null
    }

    /**
     * The [actor]'s access to [circle], or [ForbiddenException] when it has none. A Shared Login reaches only
     * the Circle it belongs to, and always as [CircleAccess.SHARED_LOGIN].
     */
    fun require(actor: Actor, circle: Circle): CircleAccess = when (actor) {
        is Account -> accessOf(actor.id, actor.role == AccountRole.OWNER, circle)
            ?: throw ForbiddenException("No access to Circle '${circle.slug}'")
        is SharedLoginActor -> if (actor.circleId == circle.id) {
            CircleAccess.SHARED_LOGIN
        } else {
            throw ForbiddenException("No access to Circle '${circle.slug}'")
        }
    }

    /**
     * The Circle with [slug], once [actor] is checked against it: NotFound when no Circle has the slug, and then the
     * same refusal as [require] when the actor may not reach that Circle.
     */
    fun circleFor(circles: CircleRepository, actor: Actor, slug: String): Circle {
        val circle = circles.findBySlug(slug) ?: throw NotFoundException("No Circle with slug '$slug'")
        require(actor, circle)
        return circle
    }
}
