package mittag.core.vocabulary

/**
 * Stable, machine-readable error codes returned in the `code` member of RFC 7807 problem
 * responses. The server speaks English only; the frontend localizes by branching on these
 * codes, so they must never be renamed without a frontend change.
 */
enum class ErrorCode {
    NOT_FOUND,
    INVALID_INPUT,
    UNAUTHENTICATED,
    FORBIDDEN,

    /** Wrong email or password. Mapped to HTTP 401; unknown email and wrong password look the same. */
    INVALID_CREDENTIALS,

    /** Too many failed logins from one source; the caller must wait for the window to pass. Mapped to HTTP 429. */
    TOO_MANY_ATTEMPTS,

    /** A Circle with this slug already exists. Mapped to HTTP 409, with the offending field `slug`. */
    SLUG_TAKEN,

    /** The name is already a Player's in some Circle, ignoring case and spacing. Mapped to HTTP 409, with the offending field `name`. */
    PLAYER_NAME_TAKEN,
}

/** Base of the exceptions a use case throws; the web adapter maps each [code] to an HTTP status. */
open class ApiException(
    val code: ErrorCode,
    message: String,
) : RuntimeException(message)

/** Thrown when a request needs an actor and carries none, such as a Circle read without any session. Mapped to HTTP 401. */
class UnauthenticatedException(message: String) : ApiException(ErrorCode.UNAUTHENTICATED, message)

/** Thrown when the email or password does not match an account. Mapped to HTTP 401. */
class InvalidCredentialsException(message: String) : ApiException(ErrorCode.INVALID_CREDENTIALS, message)

/** Thrown when a source has failed to log in too often recently. Mapped to HTTP 429. */
class TooManyAttemptsException(message: String) : ApiException(ErrorCode.TOO_MANY_ATTEMPTS, message)

/** Thrown when a requested entity does not exist. Mapped to HTTP 404. */
class NotFoundException(message: String) : ApiException(ErrorCode.NOT_FOUND, message)

/** Thrown when the actor may not perform the operation. Mapped to HTTP 403. */
class ForbiddenException(message: String) : ApiException(ErrorCode.FORBIDDEN, message)

/**
 * Thrown when a specific field of the input fails a validation rule. Carries the offending field
 * so the REST layer can anchor the problem response to it; the frontend shows the message next to
 * that input. Mapped to HTTP 400.
 */
class InvalidFieldException(
    val field: String,
    message: String,
) : ApiException(ErrorCode.INVALID_INPUT, message)

/**
 * Thrown when a Circle is created with a slug another Circle already uses. The field is always
 * `slug`, so the frontend shows the message at the slug input. Mapped to HTTP 409.
 */
class SlugTakenException(message: String) : ApiException(ErrorCode.SLUG_TAKEN, message) {
    val field: String = "slug"
}

/**
 * Thrown when a Player is added under a name another Player already has, in any Circle. The field is always
 * `name`, and the message never says which Circle holds it. Mapped to HTTP 409.
 */
class PlayerNameTakenException(message: String) : ApiException(ErrorCode.PLAYER_NAME_TAKEN, message) {
    val field: String = "name"
}
