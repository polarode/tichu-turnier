package mittag.core.infra.security

import auth.SecureSessionTokens
import mittag.core.domain.SessionTokens

/** Driven adapter that exposes the shared token generator behind mittag's [SessionTokens] port. */
class SecureSessionTokensAdapter(
    private val tokens: SecureSessionTokens = SecureSessionTokens(),
) : SessionTokens {

    override fun generate(): String = tokens.generate()

    override fun hash(token: String): String = tokens.hash(token)
}
