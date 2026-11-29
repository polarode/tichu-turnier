package mittag.core.infra.rest

import mittag.core.application.api.AddPlayer
import mittag.core.application.api.ListPlayers
import mittag.core.domain.Actor
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * Driving adapter for the Players of a Circle. The security chain lets a Shared Login or an account session
 * through; each use case decides whether the actor may reach that Circle. Constructed as a bean by [RestConfiguration].
 */
@RestController
@RequestMapping("/api/circles/{slug}/players")
class PlayerController(
    private val listPlayers: ListPlayers,
    private val addPlayer: AddPlayer,
) {

    @GetMapping
    fun list(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
    ): PlayersDto = PlayersDto(players = listPlayers.list(actor, slug).map { it.toDto() })

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun add(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @RequestBody body: AddPlayerBody,
    ): PlayerDto = addPlayer.add(actor, slug, body.name).toDto()
}
