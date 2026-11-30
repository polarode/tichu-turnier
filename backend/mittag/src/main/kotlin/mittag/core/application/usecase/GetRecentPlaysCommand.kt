package mittag.core.application.usecase

import mittag.core.application.api.GetRecentPlays
import mittag.core.application.api.RecentPlay
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.GameType
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayDetails
import mittag.core.domain.PlayDetailsSource
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository

/** How many Plays the Circle's recent list holds. */
private const val RECENT_LIMIT = 5

/**
 * The last [RECENT_LIMIT] Plays of one Circle, newest first, with their seats and their Game Type's details. Access is
 * checked by [CircleAccessPolicy] as in ListPlayers. Each Game Type with a source is asked once, for all its Plays.
 */
class GetRecentPlaysCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val plays: PlayRepository,
    private val players: PlayerRepository,
    detailSources: List<PlayDetailsSource>,
) : GetRecentPlays {

    private val sourcesByType: Map<GameType, PlayDetailsSource> = detailSources.associateBy { it.gameType }

    override fun recent(actor: Actor, slug: String): List<RecentPlay> {
        val circle = policy.circleFor(circles, actor, slug)
        val recent = plays.findRecent(circle.id, RECENT_LIMIT)
        if (recent.isEmpty()) return emptyList()
        val seats = seatsOf(recent, players)
        val details = detailsOf(recent)
        return recent.map { play ->
            RecentPlay(
                playId = play.id,
                gameType = play.gameType,
                startedAt = play.startedAt,
                participants = seats.getValue(play.id),
                details = details[play.id],
            )
        }
    }

    /** The details of each Play whose Game Type has a source; a Play of a type with no source gets none. */
    private fun detailsOf(recent: List<Play>): Map<PlayId, PlayDetails> {
        val details = mutableMapOf<PlayId, PlayDetails>()
        for ((gameType, group) in recent.groupBy { it.gameType }) {
            val source = sourcesByType[GameType(gameType)] ?: continue
            val ids = group.map { it.id }
            val found = source.detailsOf(ids)
            for (id in ids) {
                details[id] = found[id] ?: error("Play ${id.value} of game type $gameType has no details")
            }
        }
        return details
    }
}
