package mittag.core.infra.rest

import mittag.core.domain.AccountRole
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank

/** Wire DTO for the login endpoint, validated at the boundary. */
data class LoginRequestBody(
    @field:NotBlank @field:Email val email: String,
    @field:NotBlank val password: String,
)

/** Public view of an account. Deliberately has no password hash and no session token. */
data class AccountResponse(
    val id: String,
    val email: String,
    val role: AccountRole,
)
