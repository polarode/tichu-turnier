package mittag.tichu.infra.rest

import mittag.core.domain.Actor
import mittag.tichu.application.api.RecordTichuGame
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * Driving adapter for the Tichu Games of a Circle. The security chain lets a Shared Login of the Circle or an
 * account session through; [RecordTichuGame] decides which Circle the actor may reach. Constructed as a bean by
 * [TichuRestConfiguration].
 */
@RestController
@RequestMapping("/api/circles/{slug}/tichu/games")
class TichuGameController(
    private val recordTichuGame: RecordTichuGame,
) {

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun record(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @RequestBody body: TichuGameBody,
    ): TichuGameDto = recordTichuGame.record(body.toCommand(actor, slug)).toDto()
}
