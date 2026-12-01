package mittag.rebelprincess.domain

/**
 * Checks one Round's facts against the rules: the player count (3 to 6, via
 * [RoundCard.proposalRange]) and the Proposal sum against the Round Card's allowed range.
 * Individual Proposals may be negative; nothing else is checked. Throws
 * [RebelPrincessRuleViolation] when a rule is broken.
 */
fun checkRound(card: RoundCard, proposals: Collection<Int>) {
    val allowed = card.proposalRange(proposals.size)
    val sum = proposals.sum()
    if (sum !in allowed) {
        throw RebelPrincessRuleViolation(
            RebelPrincessRule.PROPOSAL_SUM,
            "Round Card ${card.name} allows a Proposal sum of ${allowed.first}..${allowed.last}, got $sum.",
        )
    }
}
