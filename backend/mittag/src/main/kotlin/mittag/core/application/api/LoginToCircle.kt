package mittag.core.application.api

/**
 * Inbound port: checks a Circle's Shared Login password and issues a session for that Circle.
 * [LoginToCircleRequest.sourceIp] feeds the per-IP limiter; a request without one is never limited.
 */
interface LoginToCircle {

    fun login(request: LoginToCircleRequest): IssuedCircleSession

    data class LoginToCircleRequest(
        val slug: String,
        val password: String,
        val sourceIp: String?,
        /** The raw token of a Shared Login session of this Circle the caller already holds, if any. It is ended once the login succeeds. */
        val previousToken: String? = null,
    )
}

/**
 * The result of a successful Shared Login. [token] is the raw opaque token the web adapter puts into
 * the Circle's cookie. It is never returned in a response body and never logged.
 */
data class IssuedCircleSession(
    val view: CircleView,
    val token: String,
)
