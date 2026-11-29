package mittag.core.application.api

/** Inbound port: ends the Shared Login session behind a raw token. Idempotent, so a missing session is not an error. */
interface LogoutFromCircle {

    fun logout(rawToken: String)
}
