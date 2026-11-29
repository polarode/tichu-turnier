package mittag.core.infra.persistence

import mittag.core.domain.Circle
import mittag.core.domain.CircleRepository
import mittag.core.vocabulary.SlugTakenException
import org.springframework.dao.DataIntegrityViolationException

/**
 * Driven adapter implementing [CircleRepository] on Spring Data JPA and PostgreSQL. The slug is unique
 * in the database as well as in the create use case, so a race between two creates is caught here and
 * answered as a slug conflict, not as a server error.
 */
class JpaCircleRepository(
    private val springData: SpringDataCircleRepository,
) : CircleRepository {

    override fun save(circle: Circle): Circle = try {
        springData.saveAndFlush(CircleEntity.from(circle)).toDomain()
    } catch (ex: DataIntegrityViolationException) {
        if (ex.mostSpecificCause.message?.contains(SLUG_UNIQUE_CONSTRAINT) == true) {
            throw SlugTakenException("A Circle with slug '${circle.slug}' already exists")
        }
        throw ex
    }

    override fun findBySlug(slug: String): Circle? = springData.findBySlug(slug)?.toDomain()

    override fun findAll(): List<Circle> = springData.findAll().map { it.toDomain() }

    override fun existsBySlug(slug: String): Boolean = springData.existsBySlug(slug)

    private companion object {
        /** Postgres names the unique constraint of `circles.slug` after its table and column. */
        const val SLUG_UNIQUE_CONSTRAINT = "circles_slug_key"
    }
}
