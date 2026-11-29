package mittag.core.infra.rest

import mittag.core.application.api.CircleView
import mittag.core.domain.Circle
import mittag.core.domain.CircleAccess

/**
 * Wire DTOs for the Circle endpoints. The bodies carry no bean-validation annotations: the use cases
 * own the field rules and answer each violation with the offending field. Unknown members are ignored.
 */
data class CreateCircleBody(
    val name: String,
    val slug: String,
    val password: String,
)

data class RenameCircleBody(
    val name: String,
)

data class SharedLoginBody(
    val password: String,
)

/** The Shared Login password someone at the table types to open the Circle. A wrong one is a 401, not a field error. */
data class CircleLoginBody(
    val password: String,
)

/** Public view of a Circle. Deliberately has no password hash. */
data class CircleResponse(
    val id: String,
    val slug: String,
    val name: String,
)

/** A Circle with the access the caller has to it. */
data class CircleViewResponse(
    val id: String,
    val slug: String,
    val name: String,
    val access: CircleAccess,
)

internal fun Circle.toResponse() = CircleResponse(id = id.value, slug = slug, name = name)

internal fun CircleView.toResponse() =
    CircleViewResponse(id = circle.id.value, slug = circle.slug, name = circle.name, access = access)
