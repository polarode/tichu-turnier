package mittag.rebelprincess.domain

/**
 * One seat's standing in a Rebel Princess Play (glossary: Proposal): the Proposals it took over the Rounds it sat in, as
 * its [total], the number of those Rounds ([roundsPlayed], at least one) and its [average] per Round.
 */
data class Standing(
    val seat: Int,
    val total: Int,
    val roundsPlayed: Int,
    val average: Double,
)

/**
 * The standings of the seats that sat in at least one of the recorded [rounds], in seat order. A seat that sat in no Round
 * has no standing; the Play's participants are not needed to compute one.
 */
fun standings(rounds: List<RecordedRound>): List<Standing> =
    rounds.flatMap { it.seats }.groupBy { it.playSeat }.toSortedMap().map { (seat, entries) ->
        val total = entries.sumOf { it.proposals }
        Standing(seat = seat, total = total, roundsPlayed = entries.size, average = total.toDouble() / entries.size)
    }
