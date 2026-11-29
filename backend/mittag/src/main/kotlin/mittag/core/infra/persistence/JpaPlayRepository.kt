package mittag.core.infra.persistence

import mittag.core.domain.Play
import mittag.core.domain.PlayRepository

/**
 * Driven adapter implementing [PlayRepository] on Spring Data JPA and PostgreSQL. The Play row is flushed before
 * its seats, so the seats' foreign key to the Play is satisfied; the caller's transaction makes the pair atomic.
 */
class JpaPlayRepository(
    private val springData: SpringDataPlayRepository,
    private val participants: SpringDataPlayParticipantRepository,
) : PlayRepository {

    override fun save(play: Play): Play {
        springData.saveAndFlush(PlayEntity.from(play))
        participants.saveAll(play.participants.map { PlayParticipantEntity.from(play.id, it) })
        return play
    }
}
