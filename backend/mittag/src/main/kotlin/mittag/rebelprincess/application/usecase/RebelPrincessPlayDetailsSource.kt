package mittag.rebelprincess.application.usecase

import mittag.core.domain.GameType
import mittag.core.domain.PlayDetails
import mittag.core.domain.PlayDetailsSource
import mittag.core.domain.PlayId
import mittag.rebelprincess.domain.ParticipantDetails
import mittag.rebelprincess.domain.REBEL_PRINCESS
import mittag.rebelprincess.domain.RebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayDetails
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import mittag.rebelprincess.domain.RebelPrincessPlayStatus
import mittag.rebelprincess.domain.winnerSeats

/**
 * The details of Rebel Princess Plays for the Circle's lists, read in one batch for all of the Plays asked for: each Play's
 * status, its Round count, its seats' totals and averages over the Rounds, and the winner seats once it is finished. A Play
 * without a Rebel Princess record is an invariant breach that names the Play.
 */
class RebelPrincessPlayDetailsSource(
    private val rebelPrincessPlays: RebelPrincessPlayRepository,
) : PlayDetailsSource {

    override val gameType: GameType = REBEL_PRINCESS

    override fun detailsOf(playIds: Collection<PlayId>): Map<PlayId, PlayDetails> {
        val recordsById = rebelPrincessPlays.findByPlayIds(playIds).associateBy { it.playId }
        return playIds.associateWith { playId ->
            val record = recordsById[playId] ?: error("Rebel Princess Play ${playId.value} has no record")
            record.details()
        }
    }

    /** The details of this Play: the totals per seat over the Rounds, and the winner seats if it is finished. */
    private fun RebelPrincessPlay.details(): RebelPrincessPlayDetails {
        val participants = rounds.flatMap { it.seats }.groupBy { it.playSeat }.toSortedMap().map { (seat, entries) ->
            val total = entries.sumOf { it.proposals }
            ParticipantDetails(
                seat = seat,
                total = total,
                roundsPlayed = entries.size,
                average = total.toDouble() / entries.size,
            )
        }
        val winners = if (status == RebelPrincessPlayStatus.FINISHED) winnerSeats(rounds).sorted() else emptyList()
        return RebelPrincessPlayDetails(
            status = status,
            roundCount = rounds.size,
            participants = participants,
            winnerSeats = winners,
        )
    }
}
