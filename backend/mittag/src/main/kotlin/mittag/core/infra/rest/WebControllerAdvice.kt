package mittag.core.infra.rest

import mittag.core.vocabulary.ApiException
import mittag.core.vocabulary.ErrorCode
import mittag.core.vocabulary.FieldAnchoredApiException
import mittag.core.vocabulary.ForbiddenException
import mittag.core.vocabulary.InvalidCredentialsException
import mittag.core.vocabulary.NotFoundException
import mittag.core.vocabulary.TooManyAttemptsException
import mittag.core.vocabulary.UnauthenticatedException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/**
 * Translates use-case exceptions into RFC 7807 problem responses, so the HTTP status is decided in
 * one place and the use cases stay transport-agnostic. Every response carries a stable `code`.
 */
@RestControllerAdvice
class WebControllerAdvice {

    @ExceptionHandler(InvalidCredentialsException::class)
    fun handleInvalidCredentials(ex: InvalidCredentialsException): ProblemDetail =
        problem(HttpStatus.UNAUTHORIZED, ex)

    /** Too many failed logins from one source: 429, the caller must wait for the window to pass. */
    @ExceptionHandler(TooManyAttemptsException::class)
    fun handleTooManyAttempts(ex: TooManyAttemptsException): ProblemDetail =
        problem(HttpStatus.TOO_MANY_REQUESTS, ex)

    /** A request body that fails bean validation: 400 with the first offending field named. */
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(ex: MethodArgumentNotValidException): ProblemDetail {
        val fieldErrors = ex.bindingResult.fieldErrors
        val message = fieldErrors
            .joinToString(", ") { "${it.field}: ${it.defaultMessage}" }
            .ifBlank { "Validation failed" }
        val problem = problemDetail(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_INPUT, message)
        fieldErrors.firstOrNull()?.field?.let { problem.setProperty("field", it) }
        return problem
    }

    /** A request that needs an actor and has none, such as a Circle read without any session: 401. */
    @ExceptionHandler(UnauthenticatedException::class)
    fun handleUnauthenticated(ex: UnauthenticatedException): ProblemDetail = problem(HttpStatus.UNAUTHORIZED, ex)

    @ExceptionHandler(NotFoundException::class)
    fun handleNotFound(ex: NotFoundException): ProblemDetail = problem(HttpStatus.NOT_FOUND, ex)

    @ExceptionHandler(ForbiddenException::class)
    fun handleForbidden(ex: ForbiddenException): ProblemDetail = problem(HttpStatus.FORBIDDEN, ex)

    /**
     * A failure anchored to one input field: the offending field travels as a member, so the frontend shows the
     * message at that input. A value already taken is 409; a value that breaks a rule is 400.
     */
    @ExceptionHandler(FieldAnchoredApiException::class)
    fun handleFieldAnchored(ex: FieldAnchoredApiException): ProblemDetail {
        val status = when (ex.code) {
            ErrorCode.SLUG_TAKEN, ErrorCode.PLAYER_NAME_TAKEN -> HttpStatus.CONFLICT
            else -> HttpStatus.BAD_REQUEST
        }
        val problem = problem(status, ex)
        problem.setProperty("field", ex.field)
        return problem
    }

    /**
     * A failure with no status of its own: a state conflict (a Play not in a state that allows the request) is 409, matched
     * by its code so the mapping stays game-agnostic. Any other plain ApiException keeps the
     * server-error status it had before.
     */
    @ExceptionHandler(ApiException::class)
    fun handleApi(ex: ApiException): ProblemDetail {
        val status = when (ex.code) {
            ErrorCode.MATCH_STATE, ErrorCode.PLAY_STATE -> HttpStatus.CONFLICT
            else -> HttpStatus.INTERNAL_SERVER_ERROR
        }
        return problem(status, ex)
    }

    /** A body that is missing a member or is ill-typed: 400, without a field, as the body is unreadable. */
    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleNotReadable(ex: HttpMessageNotReadableException): ProblemDetail =
        problemDetail(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_INPUT, "Request body is missing a field or is malformed")

    private fun problem(status: HttpStatus, ex: ApiException): ProblemDetail =
        problemDetail(status, ex.code, ex.message ?: status.reasonPhrase)
}
