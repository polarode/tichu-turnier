package mittag.rebelprincess.infra.rest

import mittag.core.domain.Actor
import mittag.core.domain.PlayId
import mittag.rebelprincess.application.api.CorrectRebelPrincessRound
import mittag.rebelprincess.application.api.DeleteRebelPrincessRound
import mittag.rebelprincess.application.api.DiscardRebelPrincessPlay
import mittag.rebelprincess.application.api.FinishRebelPrincessPlay
import mittag.rebelprincess.application.api.GetRebelPrincessPlay
import mittag.rebelprincess.application.api.RecordRebelPrincessRound
import mittag.rebelprincess.application.api.ReopenRebelPrincessPlay
import mittag.rebelprincess.application.api.StartRebelPrincessPlay
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * Driving adapter for the Rebel Princess Plays of a Circle. The security chain lets a Shared Login of the Circle or an
 * account session through; the use cases decide which Circle and which actor may act. Constructed as a bean by
 * [RebelPrincessRestConfiguration].
 */
@RestController
@RequestMapping("/api/circles/{slug}/rebel-princess/plays")
class RebelPrincessPlayController(
    private val startRebelPrincessPlay: StartRebelPrincessPlay,
    private val getRebelPrincessPlay: GetRebelPrincessPlay,
    private val recordRebelPrincessRound: RecordRebelPrincessRound,
    private val correctRebelPrincessRound: CorrectRebelPrincessRound,
    private val deleteRebelPrincessRound: DeleteRebelPrincessRound,
    private val finishRebelPrincessPlay: FinishRebelPrincessPlay,
    private val discardRebelPrincessPlay: DiscardRebelPrincessPlay,
    private val reopenRebelPrincessPlay: ReopenRebelPrincessPlay,
) {

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun start(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @RequestBody body: RebelPrincessPlayBody,
    ): RebelPrincessPlayDto = startRebelPrincessPlay.start(body.toCommand(actor, slug)).toDto()

    @GetMapping("/{playId}")
    fun progress(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @PathVariable("playId") playId: String,
    ): RebelPrincessPlayDto = getRebelPrincessPlay.progress(actor, slug, PlayId(playId)).toDto()

    @PostMapping("/{playId}/rounds")
    @ResponseStatus(HttpStatus.CREATED)
    fun recordRound(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @PathVariable("playId") playId: String,
        @RequestBody body: RebelPrincessRoundBody,
    ): RebelPrincessPlayDto = recordRebelPrincessRound.record(body.toCommand(actor, slug, PlayId(playId))).toDto()

    @PutMapping("/{playId}/rounds/{number}")
    fun correctRound(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @PathVariable("playId") playId: String,
        @PathVariable("number") number: Int,
        @RequestBody body: RebelPrincessRoundBody,
    ): RebelPrincessPlayDto =
        correctRebelPrincessRound.correct(body.toCorrectCommand(actor, slug, PlayId(playId), number)).toDto()

    @DeleteMapping("/{playId}/rounds/{number}")
    fun deleteRound(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @PathVariable("playId") playId: String,
        @PathVariable("number") number: Int,
    ): RebelPrincessPlayDto = deleteRebelPrincessRound.delete(actor, slug, PlayId(playId), number).toDto()

    @PostMapping("/{playId}/finish")
    fun finish(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @PathVariable("playId") playId: String,
    ): RebelPrincessPlayDto = finishRebelPrincessPlay.finish(actor, slug, PlayId(playId)).toDto()

    /** A Play with no Round is deleted and answered 204 with no body; one with Rounds is abandoned and answered 200. */
    @PostMapping("/{playId}/discard")
    fun discard(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @PathVariable("playId") playId: String,
    ): ResponseEntity<RebelPrincessPlayDto> = when (val result = discardRebelPrincessPlay.discard(actor, slug, PlayId(playId))) {
        is DiscardRebelPrincessPlay.Result.Abandoned -> ResponseEntity.ok(result.progress.toDto())
        DiscardRebelPrincessPlay.Result.Discarded -> ResponseEntity.noContent().build()
    }

    /** Owner-only: the security chain admits only an account session here, and the use case checks the Owner. */
    @PostMapping("/{playId}/reopen")
    fun reopen(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @PathVariable("playId") playId: String,
    ): RebelPrincessPlayDto = reopenRebelPrincessPlay.reopen(actor, slug, PlayId(playId)).toDto()
}
