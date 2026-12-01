package mittag.rebelprincess.infra.persistence

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock

/**
 * Spring Data repository for [RebelPrincessPlayEntity]. Implementation detail of the JPA adapter; the application-facing
 * port is [mittag.rebelprincess.domain.RebelPrincessPlayRepository].
 */
interface SpringDataRebelPrincessPlayRepository : JpaRepository<RebelPrincessPlayEntity, String> {

    /** The Rebel Princess Play of one Play with its row locked (`select ... for update`) until the transaction ends. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findByPlayId(playId: String): RebelPrincessPlayEntity?

    /** The rows of several Plays in one query. */
    fun findByPlayIdIn(playIds: Collection<String>): List<RebelPrincessPlayEntity>
}
