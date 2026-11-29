package mittag.core.application.api

import mittag.core.domain.Account

/**
 * Inbound port: replaces a Circle's Shared Login password, for the Owner or that Circle's Circle Admin.
 * The password must be 8 to 72 characters and is stored only as a hash. From #210 this also revokes
 * the Circle's Shared Login sessions, so the old password stops unlocking anything at once.
 */
interface SetSharedLoginPassword {

    fun set(actor: Account, slug: String, password: String)
}
