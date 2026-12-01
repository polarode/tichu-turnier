package mittag.rebelprincess.domain

import mittag.core.domain.PlayId

/** Outbound port: persistence for [RebelPrincessPlay], its status and its Rounds. Implemented in `infra/persistence`. */
interface RebelPrincessPlayRepository {

    /**
     * Stores the Rebel Princess Play of its Play with its Rounds, replacing the Rounds stored for it: a Round's contents may
     * move to another number, so the Play's Rounds are written as a whole. The Play must already be saved.
     */
    fun save(play: RebelPrincessPlay): RebelPrincessPlay

    /** The Rebel Princess Play of [playId] with its Rounds, or null when the Play is of another Game Type or does not exist. */
    fun find(playId: PlayId): RebelPrincessPlay?

    /**
     * The Rebel Princess Plays of these Plays with their Rounds, in one read; a Play that is not a Rebel Princess Play is
     * simply absent.
     */
    fun findByPlayIds(playIds: Collection<PlayId>): List<RebelPrincessPlay>

    /**
     * The Rebel Princess Play of [playId] as [find] reads it, but with its row locked until the transaction ends. A command
     * that changes the Play reads it so, and the lock serializes those commands on one Play.
     */
    fun findForUpdate(playId: PlayId): RebelPrincessPlay?

    /**
     * Removes the Rebel Princess Play of [playId] with its Rounds. The Play itself is removed through core's PlayRepository,
     * in the same transaction, and the caller deletes this first.
     */
    fun delete(playId: PlayId)
}
