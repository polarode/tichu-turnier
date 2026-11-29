package mittag.core.infra.rest

import auth.SessionCookieFactory
import auth.sourceIpOf
import mittag.core.application.api.LoginAccount
import mittag.core.application.api.LogoutAccount
import mittag.core.domain.Account
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * Driving adapter for account authentication. The raw session token is written only into the
 * httpOnly cookie and never appears in a response body. Constructed as a bean by
 * [mittag.core.infra.rest.RestConfiguration].
 */
@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val loginAccount: LoginAccount,
    private val logoutAccount: LogoutAccount,
    private val sessionCookie: SessionCookieFactory,
) {

    @PostMapping("/login")
    fun login(
        @Valid @RequestBody body: LoginRequestBody,
        request: HttpServletRequest,
        response: HttpServletResponse,
    ): AccountResponse {
        val issued = loginAccount.login(
            LoginAccount.LoginAccountRequest(
                email = body.email,
                password = body.password,
                sourceIp = sourceIpOf(request),
                previousToken = sessionCookie.read(request),
            ),
        )
        response.addHeader(HttpHeaders.SET_COOKIE, sessionCookie.session(issued.token).toString())
        return issued.account.toResponse()
    }

    /** The account behind the session cookie. The security chain has already answered 401 when there is none. */
    @GetMapping("/session")
    fun session(@AuthenticationPrincipal account: Account): AccountResponse = account.toResponse()

    /** Idempotent: a request without a cookie still answers 204 with the cookie expired. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(request: HttpServletRequest, response: HttpServletResponse) {
        sessionCookie.read(request)?.let { logoutAccount.logout(it) }
        response.addHeader(HttpHeaders.SET_COOKIE, sessionCookie.expired().toString())
    }

    private fun Account.toResponse() = AccountResponse(id = id.value, email = email, role = role)
}
