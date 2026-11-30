package mittag.core.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayDetails
import mittag.core.domain.PlayId
import java.time.Instant

/**
 * Inbound port: the last Plays of any Game Type in the Circle with [slug], newest first, each with the details its
 * Game Type contributes (null when none does). Allowed for a Shared Login of that Circle, the Owner and its Circle
 * Admins; anyone else is forbidden.
 */
interface GetRecentPlays {

    fun recent(actor: Actor, slug: String): List<RecentPlay>
}

/** One recent Play: its game type key, start time, seats in seat order and the Game Type's [details], if any. */
data class RecentPlay(
    val playId: PlayId,
    val gameType: String,
    val startedAt: Instant,
    val participants: List<PlaySeat>,
    val details: PlayDetails?,
)
