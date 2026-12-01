package mittag.core.application.usecase

import mittag.core.application.api.GetRunningPlays
import mittag.core.application.api.PlayListItem
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayDetailsSource
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository

/**
 * The Plays of one Circle still in progress, of any Game Type, most recent activity first, with no limit. Access is
 * checked by [CircleAccessPolicy] as in GetRecentPlaysCommand. Items are built by [PlayListItems].
 */
class GetRunningPlaysCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val plays: PlayRepository,
    players: PlayerRepository,
    detailSources: List<PlayDetailsSource>,
) : GetRunningPlays {

    private val items = PlayListItems(players, detailSources)

    override fun running(actor: Actor, slug: String): List<PlayListItem> {
        val circle = policy.circleFor(circles, actor, slug)
        return items.of(plays.findRunning(circle.id))
    }
}
