package mittag.core.application.usecase

import auth.FailedAttemptLimiter
import mittag.core.application.api.CircleView
import mittag.core.application.api.IssuedCircleSession
import mittag.core.application.api.LoginToCircle
import mittag.core.application.api.LogoutFromCircle
import mittag.core.domain.CircleAccess
import mittag.core.domain.CircleRepository
import mittag.core.domain.CircleSession
import mittag.core.domain.CircleSessionRepository
import mittag.core.domain.PasswordHasher
import mittag.core.domain.SessionTokens
import mittag.core.vocabulary.InvalidCredentialsException
import mittag.core.vocabulary.NotFoundException
import mittag.core.vocabulary.TooManyAttemptsException
import java.time.Clock
import java.time.Duration

/**
 * Checks a Circle's Shared Login password and issues a Shared Login session for that Circle. An unknown
 * slug is answered first, as not found. Then the source IP is checked against its own limiter, so a
 * blocked source is refused before the password is looked at.
 *
 * Only a wrong password counts as a failure. Unlike the Owner's login, a success does not clear the source's
 * history: the counter spans all Circles, so knowing one Circle's password must not reset the guessing of
 * another's. Failures simply age out of the window.
 *
 * A successful login replaces the caller's previous session of this Circle: that session is ended, so its
 * token stops working. A failed login leaves it alone.
 */
class LoginToCircleCommand(
    private val circles: CircleRepository,
    private val passwordHasher: PasswordHasher,
    private val sessions: CircleSessionRepository,
    private val sessionTokens: SessionTokens,
    private val rateLimiter: FailedAttemptLimiter,
    private val logoutFromCircle: LogoutFromCircle,
    private val clock: Clock,
    private val sessionTtl: Duration,
) : LoginToCircle {

    override fun login(request: LoginToCircle.LoginToCircleRequest): IssuedCircleSession {
        val circle = circles.findBySlug(request.slug)
            ?: throw NotFoundException("No Circle with slug '${request.slug}'")
        val sourceIp = request.sourceIp
        if (sourceIp != null && rateLimiter.isBlocked(sourceIp)) {
            throw TooManyAttemptsException("Too many failed login attempts, try again later")
        }
        if (!passwordHasher.matches(request.password, circle.sharedLoginPasswordHash)) {
            sourceIp?.let { rateLimiter.registerFailure(it) }
            throw InvalidCredentialsException("Invalid password")
        }

        val now = clock.instant()
        val rawToken = sessionTokens.generate()
        sessions.save(
            CircleSession(
                tokenHash = sessionTokens.hash(rawToken),
                circleId = circle.id,
                createdAt = now,
                renewedAt = now,
                expiresAt = now.plus(sessionTtl),
            ),
        )
        request.previousToken?.let { logoutFromCircle.logout(it) }
        return IssuedCircleSession(view = CircleView(circle, CircleAccess.SHARED_LOGIN), token = rawToken)
    }
}
