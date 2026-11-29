package mittag.core.application.api

import mittag.core.domain.Account
import mittag.core.domain.Circle
import mittag.core.domain.CircleAccess

/** Inbound port: one Circle by its slug, with the access the actor has to it. */
interface ViewCircle {

    fun view(actor: Account, slug: String): CircleView
}

/** A Circle as shown to the actor who asked for it. [access] is never [CircleAccess.SHARED_LOGIN] before #210. */
data class CircleView(
    val circle: Circle,
    val access: CircleAccess,
)
