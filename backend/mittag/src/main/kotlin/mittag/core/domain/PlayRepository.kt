package mittag.core.domain

/** Outbound port: persistence for the core [Play] index. Implemented in `infra/persistence`. */
interface PlayRepository {

    fun save(play: Play): Play

    /** The latest Play of [gameType] in [circleId] by [Play.startedAt], participants included; null when there is none. */
    fun findLatest(circleId: CircleId, gameType: GameType): Play?

    /**
     * The newest Plays of [circleId] of any Game Type, at most [limit], newest [Play.startedAt] first and then [PlayId]
     * descending, participants included.
     */
    fun findRecent(circleId: CircleId, limit: Int): List<Play>
}
