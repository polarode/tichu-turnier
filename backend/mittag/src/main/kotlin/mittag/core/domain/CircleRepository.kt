package mittag.core.domain

/** Outbound port: persistence for [Circle]. Implemented in `infra/persistence`. */
interface CircleRepository {

    fun save(circle: Circle): Circle

    /** Slugs are matched exactly: the use cases never normalize them. */
    fun findBySlug(slug: String): Circle?

    /** Every Circle, in no particular order; the use case sorts. */
    fun findAll(): List<Circle>

    fun existsBySlug(slug: String): Boolean
}
