package tichu.rules

/** The two teams of a [GameScore] in the order of its [GameFacts]. */
enum class Side {
    FIRST,
    SECOND,
}

/** Derived per player: whether the player's Tichu Call succeeded. */
data class PlayerScore(
    val tichuSuccess: Boolean,
)

/**
 * Derived per team: its [gameScore] (base score plus Tichu and Double Win bonuses)
 * and its players' scores.
 */
data class TeamScore(
    val gameScore: Int,
    val first: PlayerScore,
    val second: PlayerScore,
)

/** The derived outcome of a validated [GameFacts]; [doubleWin] names the winning team, if any. */
data class GameScore(
    val first: TeamScore,
    val second: TeamScore,
    val doubleWin: Side?,
)
