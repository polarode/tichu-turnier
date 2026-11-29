package mittag.core.application.api

import mittag.core.domain.Account

/**
 * Inbound port: verifies an account's credentials and issues a session. [LoginAccountRequest.sourceIp]
 * feeds the per-IP limiter; a request without one is never limited.
 */
interface LoginAccount {

    fun login(request: LoginAccountRequest): IssuedAccountSession

    data class LoginAccountRequest(
        val email: String,
        val password: String,
        val sourceIp: String?,
        /** The raw token of a session the caller already holds, if any. It is ended once the login succeeds. */
        val previousToken: String? = null,
    )
}

/**
 * The result of a successful login. [token] is the raw opaque token the web adapter puts into
 * the session cookie. It is never returned in a response body and never logged.
 */
data class IssuedAccountSession(
    val account: Account,
    val token: String,
)
