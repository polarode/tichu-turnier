package mittag.rebelprincess.domain

import mittag.core.domain.PlayParticipant

/**
 * The winners of a Rebel Princess Play from its [rounds] (glossary: Rebel Princess Play). The lowest
 * average Proposals per Round sat in wins; a tie goes to whoever had the most Rounds with zero or fewer
 * Proposals; participants still tied all win. Empty [rounds] have no winners. Does not re-check the
 * Rounds against their Round Cards.
 */
fun winners(rounds: List<Round>): Set<PlayParticipant> {
    if (rounds.isEmpty()) return emptySet()
    val totals = mutableMapOf<PlayParticipant, Int>()
    val counts = mutableMapOf<PlayParticipant, Int>()
    val nonPositive = mutableMapOf<PlayParticipant, Int>()
    for (round in rounds) {
        for ((participant, proposals) in round.proposals) {
            totals[participant] = totals.getOrDefault(participant, 0) + proposals
            counts[participant] = counts.getOrDefault(participant, 0) + 1
            if (proposals <= 0) nonPositive[participant] = nonPositive.getOrDefault(participant, 0) + 1
        }
    }
    val participants = totals.keys
    // Exact comparison of totals[a] / counts[a] against totals[b] / counts[b] by cross-multiplying.
    fun averageCompare(a: PlayParticipant, b: PlayParticipant): Int =
        (totals.getValue(a) * counts.getValue(b)).compareTo(totals.getValue(b) * counts.getValue(a))

    val lowestAverage = participants.filter { p -> participants.none { q -> averageCompare(q, p) < 0 } }
    val mostNonPositive = lowestAverage.maxOf { nonPositive.getOrDefault(it, 0) }
    return lowestAverage.filter { nonPositive.getOrDefault(it, 0) == mostNonPositive }.toSet()
}
