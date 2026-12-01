package mittag.rebelprincess.infra.persistence

import org.springframework.data.jpa.repository.JpaRepository

/** Spring Data repository for [RebelPrincessRoundSeatEntity]. Implementation detail of the JPA adapter. */
interface SpringDataRebelPrincessRoundSeatRepository : JpaRepository<RebelPrincessRoundSeatEntity, RebelPrincessRoundSeatKey> {

    /** The seats of all the Rounds of one Play in one query, to be grouped by Round. */
    fun findByPlayId(playId: String): List<RebelPrincessRoundSeatEntity>

    /** Deletes the seats of the Rounds of one Play; the caller's transaction makes it part of the Play's save. */
    fun deleteByPlayId(playId: String)
}
