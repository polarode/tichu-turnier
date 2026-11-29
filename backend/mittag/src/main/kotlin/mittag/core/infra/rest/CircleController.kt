package mittag.core.infra.rest

import auth.sourceIpOf
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import mittag.core.application.api.CreateCircle
import mittag.core.application.api.ListCircles
import mittag.core.application.api.LoginToCircle
import mittag.core.application.api.LogoutFromCircle
import mittag.core.application.api.RenameCircle
import mittag.core.application.api.SetSharedLoginPassword
import mittag.core.application.api.ViewCircle
import mittag.core.domain.Account
import mittag.core.domain.Actor
import mittag.core.infra.security.CircleSessionCookies
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * Driving adapter for Circles. Every route under the API prefix sits behind the account session, except the
 * Shared Login's login and logout, which the security chain opens, and the Circle read, which a Shared Login
 * session of that Circle may also reach. Each use case decides what the caller may do. Constructed as a bean by
 * [RestConfiguration].
 */
@RestController
@RequestMapping("/api/circles")
class CircleController(
    private val listCircles: ListCircles,
    private val createCircle: CreateCircle,
    private val viewCircle: ViewCircle,
    private val renameCircle: RenameCircle,
    private val setSharedLoginPassword: SetSharedLoginPassword,
    private val loginToCircle: LoginToCircle,
    private val logoutFromCircle: LogoutFromCircle,
    private val circleSessionCookies: CircleSessionCookies,
) {

    @GetMapping
    fun list(@AuthenticationPrincipal account: Account): List<CircleResponse> =
        listCircles.list(account).map { it.toResponse() }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @AuthenticationPrincipal account: Account,
        @RequestBody body: CreateCircleBody,
    ): CircleResponse = createCircle
        .create(account, CreateCircle.CreateCircleRequest(name = body.name, slug = body.slug, password = body.password))
        .toResponse()

    /**
     * Any actor that reaches the Circle: the Account, or the Circle's own Shared Login. A request with no session
     * has no Actor principal, so it arrives as null and the use case answers 401 after the 404 check.
     */
    @GetMapping("/{slug}")
    fun view(
        @AuthenticationPrincipal actor: Actor?,
        @PathVariable("slug") slug: String,
    ): CircleViewResponse = viewCircle.view(actor, slug).toResponse()

    @PatchMapping("/{slug}")
    fun rename(
        @AuthenticationPrincipal account: Account,
        @PathVariable("slug") slug: String,
        @RequestBody body: RenameCircleBody,
    ): CircleResponse = renameCircle.rename(account, slug, body.name).toResponse()

    @PutMapping("/{slug}/shared-login")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun setSharedLogin(
        @AuthenticationPrincipal account: Account,
        @PathVariable("slug") slug: String,
        @RequestBody body: SharedLoginBody,
    ) {
        setSharedLoginPassword.set(account, slug, body.password)
    }

    /**
     * Opens a Circle with its Shared Login password. The raw token goes only into the Circle's cookie. The
     * cookie the browser already holds for this Circle is the session this login replaces.
     */
    @PostMapping("/{slug}/login")
    fun login(
        @PathVariable("slug") slug: String,
        @RequestBody body: CircleLoginBody,
        request: HttpServletRequest,
        response: HttpServletResponse,
    ): CircleViewResponse {
        val cookie = circleSessionCookies.forSlug(slug)
        val issued = loginToCircle.login(
            LoginToCircle.LoginToCircleRequest(
                slug = slug,
                password = body.password,
                sourceIp = sourceIpOf(request),
                previousToken = cookie.read(request),
            ),
        )
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.session(issued.token).toString())
        return issued.view.toResponse()
    }

    /** Idempotent: a request without a cookie, or for an unknown slug, still answers 204 with the cookie expired. */
    @PostMapping("/{slug}/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(
        @PathVariable("slug") slug: String,
        request: HttpServletRequest,
        response: HttpServletResponse,
    ) {
        val cookie = circleSessionCookies.forSlug(slug)
        cookie.read(request)?.let { logoutFromCircle.logout(it) }
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.expired().toString())
    }
}
