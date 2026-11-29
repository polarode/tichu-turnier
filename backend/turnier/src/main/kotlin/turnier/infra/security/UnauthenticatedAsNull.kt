package turnier.infra.security

import auth.SessionAuthentication
import auth.SessionAuthenticator
import turnier.vocabulary.UnauthenticatedException

/**
 * Adapts a turnier session lookup, which throws [UnauthenticatedException] for an invalid
 * or expired token, to auth-core's [SessionAuthenticator], which answers null instead.
 * Turnier never renews sessions on the filter path, so the principal is never marked renewed.
 */
internal fun <P : Any> unauthenticatedAsNull(authenticate: (String) -> P): SessionAuthenticator<P> =
    SessionAuthenticator { token ->
        try {
            SessionAuthentication(authenticate(token))
        } catch (_: UnauthenticatedException) {
            null
        }
    }
