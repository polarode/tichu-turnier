package mittag.rebelprincess.application.usecase

import mittag.core.domain.GameType
import mittag.core.domain.PlayDetails
import mittag.core.domain.PlayDetailsSource
import mittag.core.domain.PlayId
import mittag.rebelprincess.domain.REBEL_PRINCESS
import mittag.rebelprincess.domain.RebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayDetails
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import mittag.rebelprincess.domain.RebelPrincessPlayStatus
import mittag.rebelprincess.domain.standings
import mittag.rebelprincess.domain.winnerSeats

/**
 * The details of Rebel Princess Plays for the Circle's lists, read in one batch for all of the Plays asked for: each Play's
 * status, its Round count, the standings of its seats over the Rounds, and the winner seats once it is finished. A Play
 * without a Rebel Princess part is an invariant breach that names the Play.
 */
class RebelPrincessPlayDetailsSource(
    private val rebelPrincessPlays: RebelPrincessPlayRepository,
) : PlayDetailsSource {

    override val gameType: GameType = REBEL_PRINCESS

    override fun detailsOf(playIds: Collection<PlayId>): Map<PlayId, PlayDetails> {
        val playsById = rebelPrincessPlays.findByPlayIds(playIds).associateBy { it.playId }
        return playIds.associateWith { playId ->
            val rebelPrincessPlay = playsById[playId] ?: error("Rebel Princess Play ${playId.value} has no Rebel Princess part")
            rebelPrincessPlay.details()
        }
    }

    /** The details of this Play: the standings over the Rounds, and the winner seats if it is finished. */
    private fun RebelPrincessPlay.details(): RebelPrincessPlayDetails = RebelPrincessPlayDetails(
        status = status,
        roundCount = rounds.size,
        standings = standings(rounds),
        winnerSeats = if (status == RebelPrincessPlayStatus.FINISHED) winnerSeats(rounds).sorted() else emptyList(),
    )
}
