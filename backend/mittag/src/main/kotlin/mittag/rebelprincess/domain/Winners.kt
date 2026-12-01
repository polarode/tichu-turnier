package mittag.rebelprincess.domain

import mittag.core.domain.PlayParticipant

/**
 * The winners of a Rebel Princess Play from its [rounds] (glossary: Rebel Princess Play). The lowest
 * average Proposals per Round sat in wins; a tie goes to whoever had the most Rounds with zero or fewer
 * Proposals; participants still tied all win. Empty [rounds] have no winners. Does not re-check the
 * Rounds against their Round Cards.
 */
fun winners(rounds: List<Round>): Set<PlayParticipant> = winnersOf(rounds.map { it.proposals })

/**
 * The winners of a Rebel Princess Play by Play seat, from its recorded [rounds]: the same rule as [winners], for the seats
 * that sat in each Round. Used where the Play's participants are not at hand, such as a Play's list details.
 */
fun winnerSeats(rounds: List<RecordedRound>): Set<Int> =
    winnersOf(rounds.map { round -> round.seats.associate { it.playSeat to it.proposals } })

/**
 * The winners among the participants keyed by [K], from the Proposals of each Round (one map per Round, keyed by the
 * participants who sat in it). Empty Rounds have no winners.
 */
private fun <K> winnersOf(proposalsByRound: List<Map<K, Int>>): Set<K> {
    if (proposalsByRound.isEmpty()) return emptySet()
    val totals = mutableMapOf<K, Int>()
    val counts = mutableMapOf<K, Int>()
    val nonPositive = mutableMapOf<K, Int>()
    for (proposals in proposalsByRound) {
        for ((participant, value) in proposals) {
            totals[participant] = totals.getOrDefault(participant, 0) + value
            counts[participant] = counts.getOrDefault(participant, 0) + 1
            if (value <= 0) nonPositive[participant] = nonPositive.getOrDefault(participant, 0) + 1
        }
    }
    val participants = totals.keys
    // Exact comparison of totals[a] / counts[a] against totals[b] / counts[b] by cross-multiplying.
    fun averageCompare(a: K, b: K): Int =
        (totals.getValue(a) * counts.getValue(b)).compareTo(totals.getValue(b) * counts.getValue(a))

    val lowestAverage = participants.filter { p -> participants.none { q -> averageCompare(q, p) < 0 } }
    val mostNonPositive = lowestAverage.maxOf { nonPositive.getOrDefault(it, 0) }
    return lowestAverage.filter { nonPositive.getOrDefault(it, 0) == mostNonPositive }.toSet()
}
