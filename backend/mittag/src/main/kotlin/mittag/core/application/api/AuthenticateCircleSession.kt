package mittag.core.application.api

import mittag.core.domain.SharedLoginActor

/**
 * Inbound port: resolves a raw Shared Login token to the Circle it unlocked, so the security filter chain can
 * authenticate a request to that Circle. Writes at most one thing: a sliding renewal of the session expiry,
 * reported by [AuthenticatedCircleSession.renewed]. Answers null for a missing, unknown or expired session.
 */
interface AuthenticateCircleSession {

    fun authenticate(rawToken: String): AuthenticatedCircleSession?
}

/** A live Shared Login session's actor, and whether this request pushed the session's expiry out. */
data class AuthenticatedCircleSession(
    val actor: SharedLoginActor,
    val renewed: Boolean,
)
