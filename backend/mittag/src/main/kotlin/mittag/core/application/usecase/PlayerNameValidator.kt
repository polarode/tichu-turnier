package mittag.core.application.usecase

import mittag.core.domain.normalizePlayerName
import mittag.core.vocabulary.InvalidFieldException

/** The rules a Player name must meet once normalized. A missing, blank or over-long name names the field `name`. */
internal object PlayerNameValidator {

    const val MAX_LENGTH = 40

    /** Returns the normalized name, or refuses a missing, blank or over-long one. */
    fun name(raw: String?): String {
        val normalized = raw?.let(::normalizePlayerName)
        if (normalized.isNullOrEmpty()) {
            throw InvalidFieldException("name", "Player name must not be blank")
        }
        if (normalized.length > MAX_LENGTH) {
            throw InvalidFieldException("name", "Player name must be at most $MAX_LENGTH characters")
        }
        return normalized
    }
}
