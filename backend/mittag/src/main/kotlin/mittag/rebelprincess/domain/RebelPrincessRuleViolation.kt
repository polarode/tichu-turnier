package mittag.rebelprincess.domain

/** One value per Rebel Princess rule check; [RebelPrincessRuleViolation] carries the failed one. */
enum class RebelPrincessRule {
    /** A Round has 3 to 6 players. */
    PLAYER_COUNT,

    /** The Proposals of a Round sum to a total its Round Card allows. */
    PROPOSAL_SUM,
}

/** Thrown when a Rebel Princess Round breaks a rule, such as a player count outside 3 to 6. */
class RebelPrincessRuleViolation(
    val reason: RebelPrincessRule,
    message: String,
) : RuntimeException(message)
