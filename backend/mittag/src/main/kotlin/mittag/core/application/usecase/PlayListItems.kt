package mittag.core.application.usecase

import mittag.core.application.api.PlayListItem
import mittag.core.domain.GameType
import mittag.core.domain.Play
import mittag.core.domain.PlayDetails
import mittag.core.domain.PlayDetailsSource
import mittag.core.domain.PlayId
import mittag.core.domain.PlayerRepository

/**
 * Builds the items of a Circle's Play lists (recent and running): each Play with its seats and the details its Game
 * Type's source gives. Each source with Plays in the list is asked once, for all of its Plays; a Play whose Game Type has
 * no source gets null details.
 */
internal class PlayListItems(
    private val players: PlayerRepository,
    detailSources: List<PlayDetailsSource>,
) {

    private val sourcesByType: Map<GameType, PlayDetailsSource> = detailSources.associateBy { it.gameType }

    /** The items of [plays], in the order given. */
    fun of(plays: List<Play>): List<PlayListItem> {
        if (plays.isEmpty()) return emptyList()
        val seats = seatsOf(plays, players)
        val details = detailsOf(plays)
        return plays.map { play ->
            PlayListItem(
                playId = play.id,
                gameType = play.gameType,
                startedAt = play.startedAt,
                lastActivityAt = play.lastActivityAt,
                participants = seats.getValue(play.id),
                details = details[play.id],
            )
        }
    }

    /** The details of each Play whose Game Type has a source; a Play of a type with no source gets none. */
    private fun detailsOf(plays: List<Play>): Map<PlayId, PlayDetails> {
        val details = mutableMapOf<PlayId, PlayDetails>()
        for ((gameType, group) in plays.groupBy { it.gameType }) {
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
