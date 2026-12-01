package mittag.rebelprincess.domain

import mittag.core.domain.PlayDetails

/**
 * What a Rebel Princess Play shows in the Circle's lists: its [status], its number of [roundCount] Rounds, the [standings] of
 * the seats that sat in a Round, in seat order, and the [winnerSeats] once the Play is finished (empty otherwise). Core carries
 * it as the Play's `details` without looking inside.
 */
data class RebelPrincessPlayDetails(
    val status: RebelPrincessPlayStatus,
    val roundCount: Int,
    val standings: List<Standing>,
    val winnerSeats: List<Int>,
) : PlayDetails
