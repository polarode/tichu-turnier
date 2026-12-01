package mittag.core.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId
import java.time.Instant

/**
 * Inbound port: the latest finished Play of [gameType] in the Circle with [slug] by last activity, or null when the
 * Circle has none of that type (glossary: Play, Game Type, Rematch). A Play still in progress is skipped. A missing, blank or unregistered game type is refused as invalid on the field
 * `gameType`. Allowed for a Shared Login of that Circle, the Owner and its Circle Admins; anyone else is forbidden.
 */
interface GetLatestPlay {

    fun latest(actor: Actor, slug: String, gameType: String?): LatestPlay?
}

/** The latest Play of a Game Type: its id, start time, last activity and seats in seat order. */
data class LatestPlay(
    val playId: PlayId,
    val startedAt: Instant,
    val lastActivityAt: Instant,
    val participants: List<PlaySeat>,
)
