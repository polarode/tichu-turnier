package mittag.tichu.domain

import mittag.core.domain.PlayId

/** Outbound port: persistence for [TichuMatch]. Implemented in `infra/persistence`. */
interface TichuMatchRepository {

    /** Stores the Match of its Play: a new one is inserted, an existing one is updated. */
    fun save(match: TichuMatch): TichuMatch

    /** Deletes the Match of [playId]; the Play itself is deleted by core's PlayRepository. */
    fun delete(playId: PlayId)

    /** The Match of [playId], or null when the Play is a Standalone Game or does not exist. */
    fun find(playId: PlayId): TichuMatch?

    /**
     * The Match of [playId] as [find] reads it, but with its row locked until the transaction ends. A command that records
     * a Game into a Match or changes its state reads it so, and the lock serializes those commands on one Match.
     */
    fun findForUpdate(playId: PlayId): TichuMatch?

    /** The Matches of these Plays in one read; a Play that is a Standalone Game or unknown is simply absent. */
    fun findByPlayIds(playIds: Collection<PlayId>): List<TichuMatch>
}
