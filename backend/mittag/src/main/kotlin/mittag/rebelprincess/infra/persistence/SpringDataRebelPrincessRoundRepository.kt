package mittag.rebelprincess.infra.persistence

import org.springframework.data.jpa.repository.JpaRepository

/** Spring Data repository for [RebelPrincessRoundEntity]. Implementation detail of the JPA adapter. */
interface SpringDataRebelPrincessRoundRepository : JpaRepository<RebelPrincessRoundEntity, String> {

    /** The Rounds of one Play in number order, oldest first. */
    fun findByPlayIdOrderByRoundNumberAsc(playId: String): List<RebelPrincessRoundEntity>
}
