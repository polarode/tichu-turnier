package mittag.core.infra.persistence

import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

/**
 * Spring Data repository for [PlayEntity]. Implementation detail of the JPA adapter; the application-facing port
 * is [mittag.core.domain.PlayRepository].
 */
interface SpringDataPlayRepository : JpaRepository<PlayEntity, String> {

    /** The latest Play of one Game Type in one Circle; served by the (circle_id, started_at) index. */
    fun findFirstByCircleIdAndGameTypeOrderByStartedAtDesc(circleId: String, gameType: String): PlayEntity?

    /** The newest Plays of one Circle of any Game Type, newest start first and then id descending. */
    fun findByCircleIdOrderByStartedAtDescIdDesc(circleId: String, pageable: Pageable): List<PlayEntity>
}
