package mittag.core.application.usecase

import mittag.core.application.api.GetRecentPlays
import mittag.core.application.api.PlayListItem
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayDetailsSource
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository

/** How many Plays the Circle's recent list holds. */
private const val RECENT_LIMIT = 100

/**
 * The last [RECENT_LIMIT] finished Plays of one Circle, newest activity first, with their seats and their Game Type's
 * details. Access is checked by [CircleAccessPolicy] as in ListPlayers. Items are built by [PlayListItems].
 */
class GetRecentPlaysCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val plays: PlayRepository,
    players: PlayerRepository,
    detailSources: List<PlayDetailsSource>,
) : GetRecentPlays {

    private val items = PlayListItems(players, detailSources)

    override fun recent(actor: Actor, slug: String): List<PlayListItem> {
        val circle = policy.circleFor(circles, actor, slug)
        return items.of(plays.findRecent(circle.id, RECENT_LIMIT))
    }
}
