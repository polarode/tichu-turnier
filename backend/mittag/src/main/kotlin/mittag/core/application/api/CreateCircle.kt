package mittag.core.application.api

import mittag.core.domain.Account
import mittag.core.domain.Circle

/**
 * Inbound port: the Owner creates a Circle. The creator becomes its Circle Admin. The name is trimmed
 * and must be 1 to 80 characters; the slug must match `a-z`, `0-9`, `-` at 3 to 40 characters and is
 * refused, not normalized, when it does not; the password must be 8 to 72 characters.
 */
interface CreateCircle {

    fun create(actor: Account, request: CreateCircleRequest): Circle

    data class CreateCircleRequest(
        val name: String,
        val slug: String,
        val password: String,
    )
}
