package mittag.tichu.infra.persistence

import org.springframework.data.jpa.repository.JpaRepository

/**
 * Spring Data repository for [TichuGameEntity]. Implementation detail of the JPA adapter; the application-facing
 * port is [mittag.tichu.domain.TichuGameRepository].
 */
interface SpringDataTichuGameRepository : JpaRepository<TichuGameEntity, String> {

    /** The Games of several Plays in one query, in game-number order. */
    fun findByPlayIdInOrderByGameNumberAsc(playIds: Collection<String>): List<TichuGameEntity>
}
