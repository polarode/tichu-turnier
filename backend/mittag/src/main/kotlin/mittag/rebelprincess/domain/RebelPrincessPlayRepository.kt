package mittag.rebelprincess.domain

import mittag.core.domain.PlayId

/** Outbound port: persistence for [RebelPrincessPlay], its status and its Rounds. Implemented in `infra/persistence`. */
interface RebelPrincessPlayRepository {

    /**
     * Stores the Rebel Princess Play of its Play with its Rounds: the status is updated or inserted, and each Round not yet
     * stored is inserted; the Rounds already stored are updated in place.
     */
    fun save(play: RebelPrincessPlay): RebelPrincessPlay

    /** The Rebel Princess Play of [playId] with its Rounds, or null when the Play is of another Game Type or does not exist. */
    fun find(playId: PlayId): RebelPrincessPlay?

    /**
     * The Rebel Princess Play of [playId] as [find] reads it, but with its row locked until the transaction ends. A command
     * that changes the Play reads it so, and the lock serializes those commands on one Play.
     */
    fun findForUpdate(playId: PlayId): RebelPrincessPlay?
}
