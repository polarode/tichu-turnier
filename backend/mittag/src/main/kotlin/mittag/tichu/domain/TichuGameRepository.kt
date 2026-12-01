package mittag.tichu.domain

import mittag.core.domain.PlayId

/** Outbound port: persistence for [TichuGame]. Implemented in `infra/persistence`. */
interface TichuGameRepository {

    fun save(game: TichuGame): TichuGame

    /** The Games of these Plays in one read, ordered by [TichuGame.number]; a Play with no Game is simply absent. */
    fun findByPlayIds(playIds: Collection<PlayId>): List<TichuGame>
}
