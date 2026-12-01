package mittag.core.infra.persistence

import mittag.core.domain.CircleId
import mittag.core.domain.GameType
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import org.springframework.data.domain.PageRequest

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

    /** The seats go first, then the Play row; the database cascade would delete them too. */
    override fun delete(id: PlayId) {
        participants.deleteByPlayId(id.value)
        springData.deleteById(id.value)
    }

    override fun find(id: PlayId): Play? {
        val row = springData.findById(id.value).orElse(null) ?: return null
        val seats = participants.findByPlayIdOrderBySeatAsc(row.id).map { it.toDomain() }
        return row.toDomain(seats)
    }

    override fun findLatest(circleId: CircleId, gameType: GameType): Play? {
        val row = springData.findFirstByCircleIdAndGameTypeAndFinishedAtIsNotNullOrderByLastActivityAtDescIdDesc(
            circleId.value,
            gameType.key,
        ) ?: return null
        val seats = participants.findByPlayIdOrderBySeatAsc(row.id).map { it.toDomain() }
        return row.toDomain(seats)
    }

    override fun findRecent(circleId: CircleId, limit: Int): List<Play> =
        withSeats(springData.findByCircleIdAndFinishedAtIsNotNullOrderByLastActivityAtDescIdDesc(
            circleId.value,
            PageRequest.of(0, limit),
        ))

    override fun findRunning(circleId: CircleId): List<Play> =
        withSeats(springData.findByCircleIdAndFinishedAtIsNullOrderByLastActivityAtDescIdDesc(circleId.value))


    /** The Plays of [rows] in their order, each with its seats in seat order, read in one query for all of them. */
    private fun withSeats(rows: List<PlayEntity>): List<Play> {
        if (rows.isEmpty()) return emptyList()
        val seatsByPlay = participants.findByPlayIdIn(rows.map { it.id }).groupBy { it.playId }
        return rows.map { row ->
            val seats = (seatsByPlay[row.id] ?: emptyList()).sortedBy { it.seat }.map { it.toDomain() }
            row.toDomain(seats)
        }
    }
}
