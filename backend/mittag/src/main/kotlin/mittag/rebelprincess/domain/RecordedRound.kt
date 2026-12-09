package mittag.rebelprincess.domain

import mittag.core.domain.PlayParticipant
import java.time.Instant

/**
 * A Round as recorded in its Play (glossary: Round): its [number] within the Play (1 up), its [card], when it was
 * [recordedAt], whether it was flagged [beschiss], and the [seats] of its players, in seat order.
 */
data class RecordedRound(
    val number: Int,
    val card: RoundCard,
    val recordedAt: Instant,
    val beschiss: Boolean,
    val seats: List<RoundSeat>,
)

/** One seated player of a recorded Round: the Play seat they sat in, their [proposals] and the [princess] they named, if any. */
data class RoundSeat(
    val playSeat: Int,
    val proposals: Int,
    val princess: Princess?,
)

/**
 * The recorded Rounds as the domain's [Round]s, the form [winners] reads. A seat is matched to the Play's participant of that
 * seat number; [participants] are the Play's participants, the ones of the Rounds' seats among them.
 */
fun List<RecordedRound>.asRounds(participants: List<PlayParticipant>): List<Round> {
    val bySeat = participants.associateBy { it.seat }
    return map { round ->
        Round(
            card = round.card,
            proposals = round.seats.associate { seat ->
                val participant = checkNotNull(bySeat[seat.playSeat]) {
                    "Round ${round.number} seats play seat ${seat.playSeat}, which is not a participant of its Play"
                }
                participant to seat.proposals
            },
        )
    }
}
