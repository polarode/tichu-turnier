package turnier.infra.security

import auth.SecureSessionTokens
import turnier.domain.SessionTokens

/** Driven adapter that exposes the shared token generator behind turnier's [SessionTokens] port. */
class SecureSessionTokensAdapter(
    private val tokens: SecureSessionTokens = SecureSessionTokens(),
) : SessionTokens {

    override fun generate(): String = tokens.generate()

    override fun hash(token: String): String = tokens.hash(token)
}
