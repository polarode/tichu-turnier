package mittag.rebelprincess.infra.persistence

import mittag.core.domain.PlayId
import mittag.rebelprincess.domain.RebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import mittag.rebelprincess.domain.RecordedRound
import mittag.rebelprincess.domain.RoundSeat

/**
 * Driven adapter implementing [RebelPrincessPlayRepository] on Spring Data JPA and PostgreSQL. The Play row is flushed
 * before its Rounds and their seats, so their foreign keys are satisfied. The Play and its participants must already be
 * saved, in the same transaction. A save replaces the Play's Rounds and their seats: a correction or a deletion can move
 * a Round's contents to another number, so the old rows are deleted and flushed before the new ones are inserted, which
 * keeps the unique (play, number) key from colliding within the transaction.
 */
class JpaRebelPrincessPlayRepository(
    private val springData: SpringDataRebelPrincessPlayRepository,
    private val rounds: SpringDataRebelPrincessRoundRepository,
    private val seats: SpringDataRebelPrincessRoundSeatRepository,
) : RebelPrincessPlayRepository {

    override fun save(play: RebelPrincessPlay): RebelPrincessPlay {
        springData.saveAndFlush(RebelPrincessPlayEntity.from(play))
        val playId = play.playId.value
        seats.deleteByPlayId(playId)
        rounds.deleteByPlayId(playId)
        rounds.flush()
        rounds.saveAllAndFlush(play.rounds.map { RebelPrincessRoundEntity.from(playId, it) })
        seats.saveAll(
            play.rounds.flatMap { round ->
                RebelPrincessRoundSeatEntity.allFrom(playId, RebelPrincessRoundEntity.idOf(playId, round.number), round.seats)
            },
        )
        return play
    }

    override fun find(playId: PlayId): RebelPrincessPlay? {
        val row = springData.findById(playId.value).orElse(null) ?: return null
        return row.toDomain(roundsOf(playId))
    }

    /** Locks the row: must run inside the transaction of the command that changes the Play. */
    override fun findForUpdate(playId: PlayId): RebelPrincessPlay? {
        val row = springData.findByPlayId(playId.value) ?: return null
        return row.toDomain(roundsOf(playId))
    }

    /** The Rounds of a Play in number order, each with its seats in seat order: two reads for all of them. */
    private fun roundsOf(playId: PlayId): List<RecordedRound> {
        val rows = rounds.findByPlayIdOrderByRoundNumberAsc(playId.value)
        if (rows.isEmpty()) return emptyList()
        val seatsByRound = seats.findByPlayId(playId.value).groupBy { it.roundId }
        return rows.map { row ->
            RecordedRound(
                number = row.roundNumber,
                card = row.roundCard,
                recordedAt = row.recordedAt,
                seats = (seatsByRound[row.id] ?: emptyList()).map { it.toDomain() }.sortedBy { it.playSeat },
            )
        }
    }
}
