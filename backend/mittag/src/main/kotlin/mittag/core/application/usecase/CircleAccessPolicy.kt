package mittag.core.application.usecase

import mittag.core.domain.Account
import mittag.core.domain.AccountId
import mittag.core.domain.AccountRole
import mittag.core.domain.Circle
import mittag.core.domain.CircleAccess
import mittag.core.domain.CircleAdminRepository
import mittag.core.vocabulary.ForbiddenException

/**
 * The rule that decides what an Account may do in a Circle. The Owner reaches every Circle, and
 * shows as [CircleAccess.OWNER] even where it is also a Circle Admin. Otherwise a Circle Admin row
 * for that Circle gives [CircleAccess.CIRCLE_ADMIN]. Anyone else gets null.
 *
 * Takes the Owner flag rather than the Account, so the non-Owner cases can be tested without a
 * second role.
 */
class CircleAccessPolicy(
    private val circleAdmins: CircleAdminRepository,
) {

    fun accessOf(actorId: AccountId, isOwner: Boolean, circle: Circle): CircleAccess? = when {
        isOwner -> CircleAccess.OWNER
        circleAdmins.isAdmin(circle.id, actorId) -> CircleAccess.CIRCLE_ADMIN
        else -> null
    }

    /** The [actor]'s access to [circle], or [ForbiddenException] when it has none. */
    fun require(actor: Account, circle: Circle): CircleAccess =
        accessOf(actor.id, actor.role == AccountRole.OWNER, circle)
            ?: throw ForbiddenException("No access to Circle '${circle.slug}'")
}
