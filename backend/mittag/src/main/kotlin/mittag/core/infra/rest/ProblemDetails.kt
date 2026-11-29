package mittag.core.infra.rest

import mittag.core.vocabulary.ErrorCode
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail

/**
 * Builds the single RFC 7807 problem shape the API returns: a status, a detail and the stable
 * machine-readable `code` the frontend localizes against. Shared by the controller advice and the
 * security filter chain so both emit exactly the same document.
 */
fun problemDetail(status: HttpStatus, code: ErrorCode, detail: String): ProblemDetail =
    ProblemDetail.forStatusAndDetail(status, detail).apply {
        setProperty("code", code.name)
    }
