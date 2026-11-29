package mittag.core.infra.rest

import mittag.core.application.api.CreateCircle
import mittag.core.application.api.ListCircles
import mittag.core.application.api.RenameCircle
import mittag.core.application.api.SetSharedLoginPassword
import mittag.core.application.api.ViewCircle
import mittag.core.domain.Account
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
 * Driving adapter for Circles. Every route under the API prefix sits behind the account session, and each
 * use case decides what the caller may do. Constructed as a bean by [RestConfiguration].
 */
@RestController
@RequestMapping("/api/circles")
class CircleController(
    private val listCircles: ListCircles,
    private val createCircle: CreateCircle,
    private val viewCircle: ViewCircle,
    private val renameCircle: RenameCircle,
    private val setSharedLoginPassword: SetSharedLoginPassword,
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

    @GetMapping("/{slug}")
    fun view(
        @AuthenticationPrincipal account: Account,
        @PathVariable("slug") slug: String,
    ): CircleViewResponse = viewCircle.view(account, slug).toResponse()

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
}
