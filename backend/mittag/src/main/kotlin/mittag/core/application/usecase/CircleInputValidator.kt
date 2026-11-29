package mittag.core.application.usecase

import mittag.core.vocabulary.InvalidFieldException

/**
 * Field rules shared by the create, rename and Shared Login password use cases, so they cannot
 * drift apart. Every failure names the offending field so the REST layer can anchor the problem
 * to it. Nothing is normalized here except the name, which is trimmed.
 */
internal object CircleInputValidator {

    const val MAX_NAME_LENGTH = 80
    const val MIN_PASSWORD_LENGTH = 8

    /**
     * bcrypt only reads the first 72 bytes of a password, and the encoder refuses more, so a password
     * is capped at 72 characters and 72 UTF-8 bytes: an umlaut counts twice towards the byte limit.
     */
    const val MAX_PASSWORD_LENGTH = 72

    private val slugPattern = Regex("[a-z0-9-]{3,40}")

    /** Returns the trimmed name, or refuses a blank or over-long one. */
    fun name(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            throw InvalidFieldException("name", "Circle name must not be blank")
        }
        if (trimmed.length > MAX_NAME_LENGTH) {
            throw InvalidFieldException("name", "Circle name must be at most $MAX_NAME_LENGTH characters")
        }
        return trimmed
    }

    fun slug(raw: String) {
        if (!slugPattern.matches(raw)) {
            throw InvalidFieldException("slug", "Circle slug must be 3 to 40 characters of a-z, 0-9 and hyphen")
        }
    }

    fun password(raw: String) {
        if (raw.length !in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH ||
            raw.toByteArray(Charsets.UTF_8).size > MAX_PASSWORD_LENGTH
        ) {
            throw InvalidFieldException(
                "password",
                "Circle password must be $MIN_PASSWORD_LENGTH to $MAX_PASSWORD_LENGTH characters",
            )
        }
    }
}
