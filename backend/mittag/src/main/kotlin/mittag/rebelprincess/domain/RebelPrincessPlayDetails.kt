package mittag.rebelprincess.domain

import mittag.core.domain.PlayDetails

/**
 * What a Rebel Princess Play shows in the Circle's lists (glossary: Rebel Princess Play): its [status], its number of
 * [roundCount] Rounds, one [ParticipantDetails] per seat that sat in a Round, in seat order, and the [winnerSeats] once the
 * Play is finished (empty otherwise). Core carries it as the Play's `details` without looking inside.
 */
data class RebelPrincessPlayDetails(
    val status: RebelPrincessPlayStatus,
    val roundCount: Int,
    val participants: List<ParticipantDetails>,
    val winnerSeats: List<Int>,
) : PlayDetails

/** One seat's Proposals over the Rounds it sat in: their [total], [roundsPlayed] and [average] (null without a Round). */
data class ParticipantDetails(
    val seat: Int,
    val total: Int,
    val roundsPlayed: Int,
    val average: Double?,
)
