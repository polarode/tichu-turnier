package mittag.core.infra.persistence

import org.springframework.data.jpa.repository.JpaRepository

/**
 * Spring Data repository for [PlayParticipantEntity]. Implementation detail of the JPA adapter, used by
 * [JpaPlayRepository] to save a Play's seats.
 */
interface SpringDataPlayParticipantRepository : JpaRepository<PlayParticipantEntity, PlayParticipantKey> {

    /** The seats of one Play, in seat order. */
    fun findByPlayIdOrderBySeatAsc(playId: String): List<PlayParticipantEntity>

    /** Deletes the seats of one Play; the caller's transaction makes it part of the Play's delete. */
    fun deleteByPlayId(playId: String)

    /** The seats of several Plays in one query; the caller groups them by play and orders them by seat. */
    fun findByPlayIdIn(playIds: Collection<String>): List<PlayParticipantEntity>
}
