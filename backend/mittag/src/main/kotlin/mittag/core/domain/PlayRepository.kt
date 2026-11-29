package mittag.core.domain

/** Outbound port: persistence for the core [Play] index. Implemented in `infra/persistence`. */
interface PlayRepository {

    fun save(play: Play): Play
}
