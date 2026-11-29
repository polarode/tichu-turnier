package mittag.core.infra.rest

import mittag.core.vocabulary.ApiException
import mittag.core.vocabulary.ErrorCode
import mittag.core.vocabulary.ForbiddenException
import mittag.core.vocabulary.InvalidCredentialsException
import mittag.core.vocabulary.InvalidFieldException
import mittag.core.vocabulary.NotFoundException
import mittag.core.vocabulary.PlayerNameTakenException
import mittag.core.vocabulary.SlugTakenException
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

    /** Field-anchored validation failure: the offending field travels as a member. */
    @ExceptionHandler(InvalidFieldException::class)
    fun handleInvalidField(ex: InvalidFieldException): ProblemDetail {
        val problem = problem(HttpStatus.BAD_REQUEST, ex)
        problem.setProperty("field", ex.field)
        return problem
    }

    /** A Circle slug another Circle already uses: 409, anchored to `slug`. */
    @ExceptionHandler(SlugTakenException::class)
    fun handleSlugTaken(ex: SlugTakenException): ProblemDetail {
        val problem = problem(HttpStatus.CONFLICT, ex)
        problem.setProperty("field", ex.field)
        return problem
    }

    /** A Player name another Player already has, in any Circle: 409, anchored to `name`. */
    @ExceptionHandler(PlayerNameTakenException::class)
    fun handlePlayerNameTaken(ex: PlayerNameTakenException): ProblemDetail {
        val problem = problem(HttpStatus.CONFLICT, ex)
        problem.setProperty("field", ex.field)
        return problem
    }

    /** A body that is missing a member or is ill-typed: 400, without a field, as the body is unreadable. */
    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleNotReadable(ex: HttpMessageNotReadableException): ProblemDetail =
        problemDetail(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_INPUT, "Request body is missing a field or is malformed")

    private fun problem(status: HttpStatus, ex: ApiException): ProblemDetail =
        problemDetail(status, ex.code, ex.message ?: status.reasonPhrase)
}
