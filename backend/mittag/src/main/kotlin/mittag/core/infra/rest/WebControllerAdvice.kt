package mittag.core.infra.rest

import mittag.core.vocabulary.ApiException
import mittag.core.vocabulary.ErrorCode
import mittag.core.vocabulary.InvalidCredentialsException
import mittag.core.vocabulary.TooManyAttemptsException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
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

    private fun problem(status: HttpStatus, ex: ApiException): ProblemDetail =
        problemDetail(status, ex.code, ex.message ?: status.reasonPhrase)
}
