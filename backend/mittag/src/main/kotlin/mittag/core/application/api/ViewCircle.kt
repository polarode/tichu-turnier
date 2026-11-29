package mittag.core.application.api

import mittag.core.domain.Actor
import mittag.core.domain.Circle
import mittag.core.domain.CircleAccess

/**
 * Inbound port: one Circle by its slug, with the access the actor has to it. A null actor is a request with
 * no session at all.
 */
interface ViewCircle {

    fun view(actor: Actor?, slug: String): CircleView
}

/** A Circle as shown to the actor who asked for it. */
data class CircleView(
    val circle: Circle,
    val access: CircleAccess,
)
