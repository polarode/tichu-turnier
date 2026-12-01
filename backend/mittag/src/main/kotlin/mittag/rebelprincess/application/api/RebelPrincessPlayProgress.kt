package mittag.rebelprincess.application.api

import mittag.core.application.api.PlaySeat
import mittag.core.domain.PlayId
import mittag.rebelprincess.domain.Princess
import mittag.rebelprincess.domain.RebelPrincessPlayStatus
import mittag.rebelprincess.domain.RoundCard
import java.time.Instant

/**
 * The progress of a Rebel Princess Play (glossary: Rebel Princess Play): its [playId], [status] and the Play's times;
 * [finishedAt] is null while it is in progress. [participants] are the Play's seats in seat order, with each Player under
 * the Player's current name and each Guest under its guest name. [rounds] are the Rounds in number order, oldest first.
 * [totals] has one entry per participant, in seat order: the Proposals summed over the Rounds the participant sat in, their
 * average and how many Rounds they sat in. [winners] are the participants who won, empty unless the Play is finished.
 */
data class RebelPrincessPlayProgress(
    val playId: PlayId,
    val status: RebelPrincessPlayStatus,
    val startedAt: Instant,
    val lastActivityAt: Instant,
    val finishedAt: Instant?,
    val participants: List<PlaySeat>,
    val rounds: List<RoundProgress>,
    val totals: List<ParticipantTotal>,
    val winners: List<PlaySeat>,
)

/** One Round as the Play reads it: its [number] (1 up), its [card], when it was recorded and its seats in seat order. */
data class RoundProgress(
    val number: Int,
    val card: RoundCard,
    val recordedAt: Instant,
    val seats: List<RoundSeatProgress>,
)

/** One seated player of a Round: the Play [seat] they sat in, their [proposals] and the [princess] they named, if any. */
data class RoundSeatProgress(
    val seat: Int,
    val proposals: Int,
    val princess: Princess?,
)

/**
 * One participant's Proposals over the Rounds they sat in: their [total], their [average] (null without a Round) and the
 * number of Rounds they sat in, [roundsPlayed].
 */
data class ParticipantTotal(
    val seat: Int,
    val total: Int,
    val average: Double?,
    val roundsPlayed: Int,
)
