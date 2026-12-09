package mittag.rebelprincess.infra.persistence

import mittag.core.domain.PlayId
import mittag.rebelprincess.domain.RebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import mittag.rebelprincess.domain.RecordedRound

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
        deleteRoundsOf(playId)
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
        return row.toDomain(roundsByPlay(listOf(playId.value))[playId.value].orEmpty())
    }

    /** Two batch reads for all of the Plays: their rows, then their Rounds with the seats of those Rounds. */
    override fun findByPlayIds(playIds: Collection<PlayId>): List<RebelPrincessPlay> {
        if (playIds.isEmpty()) return emptyList()
        val ids = playIds.map { it.value }
        val rows = springData.findByPlayIdIn(ids)
        val roundsByPlay = roundsByPlay(ids)
        return rows.map { row -> row.toDomain(roundsByPlay[row.playId].orEmpty()) }
    }

    /** Locks the row: must run inside the transaction of the command that changes the Play. */
    override fun findForUpdate(playId: PlayId): RebelPrincessPlay? {
        val row = springData.findByPlayId(playId.value) ?: return null
        return row.toDomain(roundsByPlay(listOf(playId.value))[playId.value].orEmpty())
    }

    /** Deletes the Rounds and their seats first, then the row; the caller deletes the Play's index row after. */
    override fun delete(playId: PlayId) {
        deleteRoundsOf(playId.value)
        springData.deleteById(playId.value)
    }

    private fun deleteRoundsOf(playId: String) {
        seats.deleteByPlayId(playId)
        rounds.deleteByPlayId(playId)
        rounds.flush()
    }

    /** The Rounds of the Plays, each Play's in number order with its seats in seat order, read in two queries for all of them. */
    private fun roundsByPlay(playIds: Collection<String>): Map<String, List<RecordedRound>> {
        if (playIds.isEmpty()) return emptyMap()
        val rows = rounds.findByPlayIdIn(playIds)
        if (rows.isEmpty()) return emptyMap()
        val seatsByRound = seats.findByPlayIdIn(playIds).groupBy { it.roundId }
        return rows.groupBy { it.playId }.mapValues { (_, playRows) ->
            playRows.sortedBy { it.roundNumber }.map { row ->
                RecordedRound(
                    number = row.roundNumber,
                    card = row.roundCard,
                    recordedAt = row.recordedAt,
                    beschiss = row.beschiss,
                    seats = (seatsByRound[row.id] ?: emptyList()).map { it.toDomain() }.sortedBy { it.playSeat },
                )
            }
        }
    }
}
