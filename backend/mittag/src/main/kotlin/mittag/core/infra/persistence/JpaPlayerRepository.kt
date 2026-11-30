package mittag.core.infra.persistence

import mittag.core.domain.CircleId
import mittag.core.domain.Player
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayerRepository
import mittag.core.domain.playerNameKey
import mittag.core.vocabulary.PlayerNameTakenException
import org.hibernate.exception.ConstraintViolationException
import org.springframework.dao.DataIntegrityViolationException

/**
 * Driven adapter implementing [PlayerRepository] on Spring Data JPA and PostgreSQL. The name is unique in the
 * database as well as in the add use case, so a race between two adds is caught here and answered as a name
 * taken, not as a server error.
 */
class JpaPlayerRepository(
    private val springData: SpringDataPlayerRepository,
) : PlayerRepository {

    override fun save(player: Player): Player = try {
        springData.saveAndFlush(PlayerEntity.from(player)).toDomain()
    } catch (ex: DataIntegrityViolationException) {
        if (violatesNameKey(ex)) {
            throw PlayerNameTakenException("A Player named '${player.name}' already exists")
        }
        throw ex
    }

    override fun existsByNameKey(nameKey: String): Boolean = springData.existsByNameKey(nameKey)

    override fun findByCircle(circleId: CircleId): List<Player> =
        springData.findByCircleId(circleId.value).map { it.toDomain() }

    override fun findByIds(ids: Collection<PlayerId>): List<Player> =
        springData.findAllById(ids.map { it.value }).map { it.toDomain() }

    /**
     * Hibernate reads the violated constraint's name out of the driver's server error (its PostgreSQL dialect parses
     * the message), so the check needs no PostgreSQL driver on this module's compile classpath. Walks the cause
     * chain down to Hibernate's exception.
     */
    private fun violatesNameKey(ex: DataIntegrityViolationException): Boolean {
        var cause: Throwable? = ex
        while (cause != null) {
            if (cause is ConstraintViolationException) {
                return cause.constraintName == NAME_KEY_CONSTRAINT
            }
            cause = cause.cause
        }
        return false
    }

    private companion object {
        /** The constraint named in V5__players_and_memberships.sql. */
        const val NAME_KEY_CONSTRAINT = "players_name_key_key"
    }
}
