package tichu.rules

/**
 * The recorded facts of one player in a game: finish [position] (1 = first out; null
 * when the player never finished, i.e. lost a Double Win), the [call] made and the
 * [bombs] played. Tichu success is never recorded; it is derived by [score].
 */
data class PlayerFacts(
    val position: Int?,
    val call: TichuCall,
    val bombs: Int,
)

/**
 * The recorded facts of one team: its [baseScore] (card points before bonuses) and its
 * two players.
 */
data class TeamFacts(
    val baseScore: Int,
    val first: PlayerFacts,
    val second: PlayerFacts,
)

/**
 * One completed game of Tichu between two teams. [beschiss] is a playful flag that
 * carries no scoring consequence.
 */
data class GameFacts(
    val first: TeamFacts,
    val second: TeamFacts,
    val beschiss: Boolean = false,
)
