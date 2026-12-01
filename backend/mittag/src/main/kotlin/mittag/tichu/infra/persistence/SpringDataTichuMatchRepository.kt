package mittag.tichu.infra.persistence

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock

/**
 * Spring Data repository for [TichuMatchEntity]. Implementation detail of the JPA adapter; the application-facing port
 * is [mittag.tichu.domain.TichuMatchRepository].
 */
interface SpringDataTichuMatchRepository : JpaRepository<TichuMatchEntity, String> {

    /** The Matches of several Plays in one query. */
    fun findByPlayIdIn(playIds: Collection<String>): List<TichuMatchEntity>

    /** The Match of one Play with its row locked (`select ... for update`) until the transaction ends. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findByPlayId(playId: String): TichuMatchEntity?
}
