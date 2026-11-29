package auth

/**
 * Resolves a raw session token to the app's principal. Returns null for an invalid or
 * expired token; the filter then leaves the request unauthenticated. Implemented by the
 * app (typically as a thin adapter over its own session lookup).
 */
fun interface SessionAuthenticator<P : Any> {
    fun authenticate(token: String): SessionAuthentication<P>?
}

/**
 * A successful session lookup: the [principal] plus whether the app pushed the session's
 * expiry out ([renewed]). When [renewed] is true the filter re-issues the session cookie
 * with the same token and a fresh max-age, so the browser's expiry follows the server's
 * sliding window. Apps that never renew keep the default `false`.
 */
data class SessionAuthentication<P : Any>(
    val principal: P,
    val renewed: Boolean = false,
)
