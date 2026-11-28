package tichu.rules

/**
 * A player's pre-deal announcement: none, small Tichu (after first card) or grand
 * Tichu (before any card). A small Tichu is worth a fixed 100; a grand Tichu is worth
 * the [ScoringRules.grandTichuBonus].
 *
 * Apps persist the constant names (turnier's `tichu_call` column), so renaming one
 * breaks stored games.
 */
enum class TichuCall {
    NONE,
    SMALL,
    GRAND,
}
