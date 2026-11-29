package mittag.tichu.infra.persistence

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
}
