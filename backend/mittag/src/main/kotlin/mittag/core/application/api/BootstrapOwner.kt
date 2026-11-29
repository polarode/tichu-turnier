package mittag.core.application.api

import mittag.core.domain.Account

/** Inbound port: makes sure the configured Owner exists and carries the configured credential. */
fun interface BootstrapOwner {

    /** Returns the configured Owner, or null when no Owner is configured. */
    fun ensureOwner(): Account?
}
