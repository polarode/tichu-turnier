package mittag.core.application.api

/** Inbound port: ends the session behind a raw token. Idempotent, so a missing session is not an error. */
interface LogoutAccount {

    fun logout(rawToken: String)
}
