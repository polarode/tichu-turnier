package turnier.infra.security

import auth.SessionAuthenticator
import turnier.vocabulary.UnauthenticatedException

/**
 * Adapts a turnier session lookup, which throws [UnauthenticatedException] for an invalid
 * or expired token, to auth-core's [SessionAuthenticator], which answers null instead.
 */
internal fun <P : Any> unauthenticatedAsNull(authenticate: (String) -> P): SessionAuthenticator<P> =
    SessionAuthenticator { token ->
        try {
            authenticate(token)
        } catch (_: UnauthenticatedException) {
            null
        }
    }
