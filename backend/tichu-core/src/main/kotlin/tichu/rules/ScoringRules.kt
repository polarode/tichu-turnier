package tichu.rules

/**
 * The bonus amounts an app scores with. A small Tichu is fixed at 100 and is not
 * configurable here.
 */
data class ScoringRules(
    val grandTichuBonus: Int = 200,
    val doubleWinBonus: Int = 200,
)
