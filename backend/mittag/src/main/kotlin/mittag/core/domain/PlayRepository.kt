package mittag.core.domain

/**
 * Outbound port: persistence for the core [Play] index. Implemented in `infra/persistence`.
 *
 * The reads split by state (ADR 0005): a Play is in progress while its [Play.finishedAt] is null. Every read orders by
 * [Play.lastActivityAt] descending and then [PlayId] descending, and returns participants in seat order.
 */
interface PlayRepository {

    fun save(play: Play): Play

    /**
     * Deletes the Play with [id] and its participants. A Game Type deletes its own record first; a Play that does not
     * exist is left alone.
     */
    fun delete(id: PlayId)

    /**
     * The Play with [id], participants in seat order, whatever its Game Type or state; null when there is none. A save
     * of a Play that already exists updates its row and adds the seats it gained.
     */
    fun find(id: PlayId): Play?

    /**
     * The latest finished Play of [gameType] in [circleId] by [Play.lastActivityAt], then [PlayId] descending; a Play
     * still in progress is skipped. Null when there is none.
     */
    fun findLatest(circleId: CircleId, gameType: GameType): Play?

    /**
     * The newest finished Plays of [circleId] of any Game Type, at most [limit]. Plays still in progress are left out.
     */
    fun findRecent(circleId: CircleId, limit: Int): List<Play>

    /** Every Play of [circleId] of any Game Type that is still in progress (finishedAt null), with no limit. */
    fun findRunning(circleId: CircleId): List<Play>
}
