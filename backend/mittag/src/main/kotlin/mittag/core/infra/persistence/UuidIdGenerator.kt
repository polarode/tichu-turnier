package mittag.core.infra.persistence

import mittag.core.domain.IdGenerator
import java.util.UUID

/** Driven adapter for the [IdGenerator] port, backed by random UUIDs. */
class UuidIdGenerator : IdGenerator {
    override fun newId(): String = UUID.randomUUID().toString()
}
