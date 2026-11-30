package mittag.tichu.domain

import mittag.core.domain.PlayId

/** Outbound port: persistence for [TichuGame]. Implemented in `infra/persistence`. */
interface TichuGameRepository {

    fun save(game: TichuGame): TichuGame

    /** The Games of these Plays in one read, in no particular order; a Play with no Game is simply absent. */
    fun findByPlayIds(playIds: Collection<PlayId>): List<TichuGame>
}
