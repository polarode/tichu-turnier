package mittag.core.application.usecase

import mittag.core.application.api.ListPlayers
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.Player
import mittag.core.domain.PlayerRepository
import mittag.core.domain.playerNameKey

/** The Players of one Circle, sorted by [playerNameKey] then name. Access is checked by [CircleAccessPolicy]. */
class ListPlayersCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
) : ListPlayers {

    override fun list(actor: Actor, slug: String): List<Player> {
        val circle = policy.circleFor(circles, actor, slug)
        return players.findByCircle(circle.id).sortedWith(compareBy({ playerNameKey(it.name) }, { it.name }))
    }
}
