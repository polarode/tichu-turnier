package mittag.tichu.infra.persistence

import org.springframework.data.jpa.repository.JpaRepository

/** Spring Data repository for [TichuGameSeatEntity]. Implementation detail of the JPA adapter. */
interface SpringDataTichuGameSeatRepository : JpaRepository<TichuGameSeatEntity, TichuGameSeatKey> {

    /** The seats of several Games in one query, to be grouped by play. */
    fun findByPlayIdIn(playIds: Collection<String>): List<TichuGameSeatEntity>
}
