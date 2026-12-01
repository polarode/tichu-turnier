package mittag.core.infra.persistence

import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

/**
 * Spring Data repository for [PlayEntity]. Implementation detail of the JPA adapter; the application-facing port
 * is [mittag.core.domain.PlayRepository]. Every query orders by last activity, then id, both descending, and the
 * lists are served by the (circle_id, last_activity_at) index.
 */
interface SpringDataPlayRepository : JpaRepository<PlayEntity, String> {

    /** The latest finished Play of one Game Type in one Circle by last activity. */
    fun findFirstByCircleIdAndGameTypeAndFinishedAtIsNotNullOrderByLastActivityAtDescIdDesc(
        circleId: String,
        gameType: String,
    ): PlayEntity?

    /** The newest finished Plays of one Circle of any Game Type by last activity. */
    fun findByCircleIdAndFinishedAtIsNotNullOrderByLastActivityAtDescIdDesc(
        circleId: String,
        pageable: Pageable,
    ): List<PlayEntity>

    /** The Plays of one Circle of any Game Type still in progress, by last activity. */
    fun findByCircleIdAndFinishedAtIsNullOrderByLastActivityAtDescIdDesc(circleId: String): List<PlayEntity>
}
