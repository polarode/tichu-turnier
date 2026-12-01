package mittag.tichu.infra.rest

import mittag.core.domain.Actor
import mittag.core.domain.PlayId
import mittag.tichu.application.api.AbandonTichuMatch
import mittag.tichu.application.api.CreateTichuMatch
import mittag.tichu.application.api.DrawTichuMatch
import mittag.tichu.application.api.GetTichuMatch
import mittag.tichu.application.api.RecordTichuMatchGame
import mittag.tichu.application.api.ReopenTichuMatch
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * Driving adapter for the Tichu Matches of a Circle (ADR 0005). The security chain lets a Shared Login of the Circle or
 * an account session through, except reopen, which needs an account session; the use cases decide which Circle and
 * which actor may act. Constructed as a bean by [TichuRestConfiguration].
 */
@RestController
@RequestMapping("/api/circles/{slug}/tichu/matches")
class TichuMatchController(
    private val createTichuMatch: CreateTichuMatch,
    private val getTichuMatch: GetTichuMatch,
    private val recordTichuMatchGame: RecordTichuMatchGame,
    private val abandonTichuMatch: AbandonTichuMatch,
    private val drawTichuMatch: DrawTichuMatch,
    private val reopenTichuMatch: ReopenTichuMatch,
) {

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @RequestBody body: TichuMatchBody,
    ): TichuMatchDto = createTichuMatch.create(body.toCreateCommand(actor, slug)).toDto()

    @GetMapping("/{playId}")
    fun progress(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @PathVariable("playId") playId: String,
    ): TichuMatchDto = getTichuMatch.progress(actor, slug, PlayId(playId)).toDto()

    @PostMapping("/{playId}/games")
    @ResponseStatus(HttpStatus.CREATED)
    fun recordGame(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @PathVariable("playId") playId: String,
        @RequestBody body: TichuGameBody,
    ): TichuMatchDto = recordTichuMatchGame.record(body.toMatchCommand(actor, slug, PlayId(playId))).toDto()

    /** 200 with the Match's progress when it is Abandoned; 204 with no body when it had no Game and is discarded. */
    @PostMapping("/{playId}/abandon")
    fun abandon(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @PathVariable("playId") playId: String,
    ): ResponseEntity<TichuMatchDto> = when (val result = abandonTichuMatch.abandon(actor, slug, PlayId(playId))) {
        is AbandonTichuMatch.Result.Abandoned -> ResponseEntity.ok(result.progress.toDto())
        AbandonTichuMatch.Result.Discarded -> ResponseEntity.noContent().build()
    }

    @PostMapping("/{playId}/draw")
    fun draw(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @PathVariable("playId") playId: String,
    ): TichuMatchDto = drawTichuMatch.draw(actor, slug, PlayId(playId)).toDto()

    @PostMapping("/{playId}/reopen")
    fun reopen(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @PathVariable("playId") playId: String,
    ): TichuMatchDto = reopenTichuMatch.reopen(actor, slug, PlayId(playId)).toDto()
}
