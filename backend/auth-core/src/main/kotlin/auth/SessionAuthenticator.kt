package auth

/**
 * Resolves a raw session token to the app's principal. Returns null for an invalid or
 * expired token; the filter then leaves the request unauthenticated. Implemented by the
 * app (typically as a thin adapter over its own session lookup).
 */
fun interface SessionAuthenticator<P : Any> {
    fun authenticate(token: String): P?
}
