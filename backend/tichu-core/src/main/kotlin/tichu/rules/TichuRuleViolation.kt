package tichu.rules

/** One value per rule check of a game; [TichuRuleViolation] carries the failed one. */
enum class RuleViolation {
    /** A Double Win needs base scores 0/0. */
    DOUBLE_WIN_BASE_SCORE,

    /** Without a Double Win the two base scores sum to 100. */
    BASE_SCORE_SUM,

    /** In a Double Win the winners hold positions 1 and 2 and the losers have none. */
    DOUBLE_WIN_POSITIONS,

    /** Without a Double Win the positions are exactly 1..4. */
    POSITIONS,

    /** Bombs played are between 0 and 3. */
    BOMBS,
}

/** Thrown by [score] when a [GameFacts] breaks a Tichu rule. */
class TichuRuleViolation(
    val reason: RuleViolation,
    message: String,
) : RuntimeException(message)
