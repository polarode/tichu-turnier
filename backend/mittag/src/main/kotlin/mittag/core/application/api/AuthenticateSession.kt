package mittag.core.application.api

import mittag.core.domain.Account

/**
 * Inbound port: resolves a raw session token to the account it belongs to, so the security filter
 * chain can authenticate every request. Writes at most one thing: a sliding renewal of the session
 * expiry, reported by [AuthenticatedSession.renewed]. Answers null for a missing, unknown or
 * expired session.
 */
interface AuthenticateSession {

    fun authenticate(rawToken: String): AuthenticatedSession?
}

/** A live session's account, and whether this request pushed the session's expiry out. */
data class AuthenticatedSession(
    val account: Account,
    val renewed: Boolean,
)
