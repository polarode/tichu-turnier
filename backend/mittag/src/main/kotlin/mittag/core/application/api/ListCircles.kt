package mittag.core.application.api

import mittag.core.domain.Account
import mittag.core.domain.Circle

/** Inbound port: the Owner's list of every Circle in the deployment, sorted by name. */
interface ListCircles {

    fun list(actor: Account): List<Circle>
}
