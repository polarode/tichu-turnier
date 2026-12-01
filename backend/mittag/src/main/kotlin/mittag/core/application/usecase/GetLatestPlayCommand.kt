package mittag.core.application.usecase

import mittag.core.application.api.GetLatestPlay
import mittag.core.application.api.LatestPlay
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository

/**
 * The latest finished Play of a registered Game Type in one Circle, by last activity, with each seat's current Player
 * name. Access is checked by [CircleAccessPolicy] before the game type is resolved, as in ListPlayers.
 */
class GetLatestPlayCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val gameTypes: GameTypes,
    private val plays: PlayRepository,
    private val players: PlayerRepository,
) : GetLatestPlay {

    override fun latest(actor: Actor, slug: String, gameType: String?): LatestPlay? {
        val circle = policy.circleFor(circles, actor, slug)
        val type = gameTypes.resolve(gameType)
        val play = plays.findLatest(circle.id, type) ?: return null
        val seats = seatsOf(listOf(play), players).getValue(play.id)
        return LatestPlay(
            playId = play.id,
            startedAt = play.startedAt,
            lastActivityAt = play.lastActivityAt,
            participants = seats,
        )
    }
}
