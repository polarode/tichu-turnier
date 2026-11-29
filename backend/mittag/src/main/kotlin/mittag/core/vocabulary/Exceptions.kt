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
}

/** Base of the exceptions a use case throws; the web adapter maps each [code] to an HTTP status. */
open class ApiException(
    val code: ErrorCode,
    message: String,
) : RuntimeException(message)

/** Thrown when the email or password does not match an account. Mapped to HTTP 401. */
class InvalidCredentialsException(message: String) : ApiException(ErrorCode.INVALID_CREDENTIALS, message)

/** Thrown when a source has failed to log in too often recently. Mapped to HTTP 429. */
class TooManyAttemptsException(message: String) : ApiException(ErrorCode.TOO_MANY_ATTEMPTS, message)
