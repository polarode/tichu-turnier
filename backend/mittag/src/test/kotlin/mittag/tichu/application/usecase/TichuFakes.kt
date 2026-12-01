package mittag.tichu.application.usecase

import mittag.core.domain.PlayId
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.TichuMatch
import mittag.tichu.domain.TichuMatchRepository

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
        games.filter { it.playId in playIds }.sortedBy { it.number }
}

/** Keeps the Tichu Matches by Play id; a save replaces the Match of that Play. */
internal class InMemoryTichuMatchRepository : TichuMatchRepository {

    private val matches = LinkedHashMap<String, TichuMatch>()

    /** Every Match as last saved, in the order their Plays were first saved. */
    val saved: List<TichuMatch> get() = matches.values.toList()

    override fun save(match: TichuMatch): TichuMatch {
        matches[match.playId.value] = match
        return match
    }

    override fun delete(playId: PlayId) {
        matches.remove(playId.value)
    }

    override fun find(playId: PlayId): TichuMatch? = matches[playId.value]

    override fun findForUpdate(playId: PlayId): TichuMatch? = matches[playId.value]

    override fun findByPlayIds(playIds: Collection<PlayId>): List<TichuMatch> =
        playIds.mapNotNull { matches[it.value] }
}
