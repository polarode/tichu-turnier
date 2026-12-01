package mittag.tichu.infra.persistence

import mittag.core.domain.PlayId
import mittag.tichu.domain.TichuMatch
import mittag.tichu.domain.TichuMatchRepository

/**
 * Driven adapter implementing [TichuMatchRepository] on Spring Data JPA and PostgreSQL. The Play must already be saved,
 * in the same transaction, as the Match's row points to it.
 */
class JpaTichuMatchRepository(
    private val springData: SpringDataTichuMatchRepository,
) : TichuMatchRepository {

    override fun save(match: TichuMatch): TichuMatch {
        springData.saveAndFlush(TichuMatchEntity.from(match))
        return match
    }

    override fun delete(playId: PlayId) = springData.deleteById(playId.value)

    override fun find(playId: PlayId): TichuMatch? = springData.findById(playId.value).orElse(null)?.toDomain()

    /** Locks the Match's row: must run inside the transaction of the command that changes the Match. */
    override fun findForUpdate(playId: PlayId): TichuMatch? = springData.findByPlayId(playId.value)?.toDomain()

    /** One batch read of the Match rows of the Plays; no query at all for an empty list. */
    override fun findByPlayIds(playIds: Collection<PlayId>): List<TichuMatch> {
        if (playIds.isEmpty()) return emptyList()
        return springData.findByPlayIdIn(playIds.map { it.value }).map { it.toDomain() }
    }
}
