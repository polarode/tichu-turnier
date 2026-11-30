package mittag.tichu.application.usecase

import mittag.core.domain.PlayId
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuGameRepository

/** Keeps the recorded Tichu Games in insertion order, so a test can see what a refused use case left behind. */
internal class InMemoryTichuGameRepository : TichuGameRepository {

    private val games = mutableListOf<TichuGame>()

    /** Every Game saved so far, in the order they were saved. */
    val saved: List<TichuGame> get() = games.toList()

    override fun save(game: TichuGame): TichuGame {
        games += game
        return game
    }

    override fun findByPlayIds(playIds: Collection<PlayId>): List<TichuGame> =
        games.filter { it.playId in playIds }
}
