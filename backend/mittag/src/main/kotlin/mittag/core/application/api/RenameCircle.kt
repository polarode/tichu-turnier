package mittag.core.application.api

import mittag.core.domain.Account
import mittag.core.domain.Circle

/**
 * Inbound port: changes a Circle's name, for the Owner or that Circle's Circle Admin. The slug and the
 * Shared Login password are left as they are.
 */
interface RenameCircle {

    fun rename(actor: Account, slug: String, name: String): Circle
}
