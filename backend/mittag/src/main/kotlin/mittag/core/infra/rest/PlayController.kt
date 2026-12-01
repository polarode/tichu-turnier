package mittag.core.infra.rest

import mittag.core.application.api.GetLatestPlay
import mittag.core.application.api.GetRecentPlays
import mittag.core.application.api.GetRunningPlays
import mittag.core.domain.Actor
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * Driving adapter for the Plays of a Circle. The security chain lets a Shared Login or an account session through;
 * [GetLatestPlay] decides which Circle the actor may reach. Constructed as a bean by [RestConfiguration].
 */
@RestController
@RequestMapping("/api/circles/{slug}/plays")
class PlayController(
    private val getLatestPlay: GetLatestPlay,
    private val getRecentPlays: GetRecentPlays,
    private val getRunningPlays: GetRunningPlays,
) {

    /** The Circle's last five finished Plays of any Game Type, most recent activity first; an empty list when it has none. */
    @GetMapping("/recent")
    fun recent(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
    ): List<PlayListItemDto> = getRecentPlays.recent(actor, slug).map { it.toDto() }

    /** The Circle's Plays of any Game Type still in progress, most recent activity first; an empty list when it has none. */
    @GetMapping("/running")
    fun running(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
    ): List<PlayListItemDto> = getRunningPlays.running(actor, slug).map { it.toDto() }

    /** 200 with the latest Play of [gameType], or 204 with no body when the Circle has none of that type. */
    @GetMapping("/latest")
    fun latest(
        @AuthenticationPrincipal actor: Actor,
        @PathVariable("slug") slug: String,
        @RequestParam(name = "gameType", required = false) gameType: String?,
    ): ResponseEntity<LatestPlayDto> {
        val latest = getLatestPlay.latest(actor, slug, gameType) ?: return ResponseEntity.noContent().build()
        return ResponseEntity.ok(latest.toDto())
    }
}
