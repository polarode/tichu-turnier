package mittag.tichu.infra.persistence

import mittag.core.domain.PlayId
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuGameRepository

/**
 * Driven adapter implementing [TichuGameRepository] on Spring Data JPA and PostgreSQL. The Game row is flushed
 * before its seats, so the seats' foreign key to it is satisfied. The Play and its participants must already be
 * saved, in the same transaction.
 */
class JpaTichuGameRepository(
    private val springData: SpringDataTichuGameRepository,
    private val seats: SpringDataTichuGameSeatRepository,
) : TichuGameRepository {

    override fun save(game: TichuGame): TichuGame {
        springData.saveAndFlush(TichuGameEntity.from(game))
        seats.saveAll(TichuGameSeatEntity.allFrom(game))
        return game
    }

    /** Two batch reads: the Game rows of the Plays in game-number order, and the seats of all of them, grouped back to their Games. */
    override fun findByPlayIds(playIds: Collection<PlayId>): List<TichuGame> {
        val rows = springData.findByPlayIdInOrderByGameNumberAsc(playIds.map { it.value })
        if (rows.isEmpty()) return emptyList()
        val seatsByGame = seats.findByGameIdIn(rows.map { it.id }).groupBy { it.gameId }
        return rows.map { row -> row.toDomain(seatsByGame[row.id] ?: emptyList()) }
    }
}
