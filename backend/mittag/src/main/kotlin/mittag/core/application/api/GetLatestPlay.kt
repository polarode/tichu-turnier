package mittag.core.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId
import java.time.Instant

/**
 * Inbound port: the latest Play of [gameType] in the Circle with [slug], or null when the Circle has none of that
 * type (glossary: Play, Game Type). A missing, blank or unregistered game type is refused as invalid on the field
 * `gameType`. Allowed for a Shared Login of that Circle, the Owner and its Circle Admins; anyone else is forbidden.
 */
interface GetLatestPlay {

    fun latest(actor: Actor, slug: String, gameType: String?): LatestPlay?
}

/** The latest Play of a Game Type: its id, start time and seats in seat order. */
data class LatestPlay(
    val playId: PlayId,
    val startedAt: Instant,
    val participants: List<PlaySeat>,
)
