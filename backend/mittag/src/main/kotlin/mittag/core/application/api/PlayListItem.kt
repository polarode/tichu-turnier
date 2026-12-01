package mittag.core.application.api

import mittag.core.domain.PlayDetails
import mittag.core.domain.PlayId
import java.time.Instant

/**
 * One Play of a Circle's list (recent or running): its game type key, start time, last activity, seats in seat order and
 * the Game Type's [details], if any.
 */
data class PlayListItem(
    val playId: PlayId,
    val gameType: String,
    val startedAt: Instant,
    val lastActivityAt: Instant,
    val participants: List<PlaySeat>,
    val details: PlayDetails?,
)
