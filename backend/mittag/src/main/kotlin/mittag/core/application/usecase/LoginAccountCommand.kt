package mittag.core.application.usecase

import auth.FailedAttemptLimiter
import mittag.core.application.api.IssuedAccountSession
import mittag.core.application.api.LoginAccount
import mittag.core.application.api.LogoutAccount
import mittag.core.domain.AccountRepository
import mittag.core.domain.PasswordHasher
import mittag.core.domain.normalizeEmail
import mittag.core.vocabulary.InvalidCredentialsException
import mittag.core.vocabulary.TooManyAttemptsException
import java.time.Clock

/**
 * Verifies credentials and issues a session. Unknown email and wrong password fail the same way,
 * so callers cannot probe which accounts exist.
 *
 * Failed logins are counted per source IP. A blocked source is refused before the password is
 * checked, with its own code, so the caller knows to wait rather than doubt the password. Only
 * wrong credentials count as failures, and a successful login clears the source's history.
 *
 * A successful login replaces the caller's previous session: that session is ended, so its token
 * stops working. A failed login leaves it alone.
 */
class LoginAccountCommand(
    private val accounts: AccountRepository,
    private val passwordHasher: PasswordHasher,
    private val sessionIssuer: AccountSessionIssuer,
    private val rateLimiter: FailedAttemptLimiter,
    private val logoutAccount: LogoutAccount,
    private val clock: Clock,
) : LoginAccount {

    override fun login(request: LoginAccount.LoginAccountRequest): IssuedAccountSession {
        val sourceIp = request.sourceIp
        if (sourceIp != null && rateLimiter.isBlocked(sourceIp)) {
            throw TooManyAttemptsException("Too many failed login attempts, try again later")
        }
        val account = accounts.findByEmail(normalizeEmail(request.email))
        if (account == null || !passwordHasher.matches(request.password, account.passwordHash)) {
            sourceIp?.let { rateLimiter.registerFailure(it) }
            throw InvalidCredentialsException("Invalid email or password")
        }
        sourceIp?.let { rateLimiter.registerSuccess(it) }
        val issued = sessionIssuer.issue(account, clock.instant())
        request.previousToken?.let { logoutAccount.logout(it) }
        return issued
    }
}
