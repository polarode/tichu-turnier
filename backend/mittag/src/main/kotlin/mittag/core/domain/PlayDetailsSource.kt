package mittag.core.domain

/**
 * Driven port that a Game Type implements as a bean, to read its own details of many Plays in one batch (glossary:
 * Game Type). Core collects every source, calls each one once per request with the ids of its Plays, and passes the
 * answers on without looking inside them. A source answers every id it is given; one it leaves out is an invariant
 * breach. Implemented in the game's package, never in core.
 */
interface PlayDetailsSource {

    val gameType: GameType

    fun detailsOf(playIds: Collection<PlayId>): Map<PlayId, PlayDetails>
}
