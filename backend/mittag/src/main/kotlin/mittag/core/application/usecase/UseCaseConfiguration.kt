package mittag.core.application.usecase

import auth.FailedAttemptLimiter
import mittag.core.application.api.AuthenticateSession
import mittag.core.application.api.BootstrapOwner
import mittag.core.application.api.CreateCircle
import mittag.core.application.api.ListCircles
import mittag.core.application.api.LoginAccount
import mittag.core.application.api.LogoutAccount
import mittag.core.application.api.RenameCircle
import mittag.core.application.api.SetSharedLoginPassword
import mittag.core.application.api.ViewCircle
import mittag.core.domain.AccountRepository
import mittag.core.domain.AccountSessionRepository
import mittag.core.domain.CircleAdminRepository
import mittag.core.domain.CircleRepository
import mittag.core.domain.IdGenerator
import mittag.core.domain.PasswordHasher
import mittag.core.domain.SessionTokens
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock
import java.time.Duration

/**
 * The only place use cases are turned into beans. They remain plain classes; their ports are
 * injected here as constructor arguments, which Spring resolves from other beans. No @Service
 * or @Autowired anywhere.
 */
@Configuration
class UseCaseConfiguration(
    @param:Value("\${app.auth.session-ttl}") private val sessionTtl: Duration,
    @param:Value("\${app.auth.session-renew-after}") private val sessionRenewAfter: Duration,
    @param:Value("\${app.auth.login-rate-limit.max-failures:5}") private val loginMaxFailures: Int,
    @param:Value("\${app.auth.login-rate-limit.window:PT15M}") private val loginWindow: Duration,
    @param:Value("\${app.auth.owner.email:}") private val ownerEmail: String,
    @param:Value("\${app.auth.owner.password-hash:}") private val ownerPasswordHash: String,
) {

    @Bean
    fun clock(): Clock = Clock.systemUTC()

    @Bean
    fun bootstrapOwner(
        accounts: AccountRepository,
        idGenerator: IdGenerator,
        clock: Clock,
    ): BootstrapOwner = BootstrapOwnerCommand(accounts, idGenerator, clock, ownerEmail, ownerPasswordHash)

    @Bean
    fun accountSessionIssuer(
        sessions: AccountSessionRepository,
        sessionTokens: SessionTokens,
    ): AccountSessionIssuer = AccountSessionIssuer(sessions, sessionTokens, sessionTtl)

    @Bean
    fun loginRateLimiter(clock: Clock): FailedAttemptLimiter = FailedAttemptLimiter(clock, loginMaxFailures, loginWindow)

    @Bean
    fun loginAccount(
        accounts: AccountRepository,
        passwordHasher: PasswordHasher,
        sessionIssuer: AccountSessionIssuer,
        loginRateLimiter: FailedAttemptLimiter,
        logoutAccount: LogoutAccount,
        clock: Clock,
    ): LoginAccount = LoginAccountCommand(accounts, passwordHasher, sessionIssuer, loginRateLimiter, logoutAccount, clock)

    @Bean
    fun logoutAccount(
        sessions: AccountSessionRepository,
        sessionTokens: SessionTokens,
    ): LogoutAccount = LogoutAccountCommand(sessions, sessionTokens)

    @Bean
    fun authenticateSession(
        sessions: AccountSessionRepository,
        accounts: AccountRepository,
        sessionTokens: SessionTokens,
        clock: Clock,
    ): AuthenticateSession =
        AuthenticateSessionCommand(sessions, accounts, sessionTokens, clock, sessionTtl, sessionRenewAfter)

    @Bean
    fun circleAccessPolicy(circleAdmins: CircleAdminRepository): CircleAccessPolicy = CircleAccessPolicy(circleAdmins)

    @Bean
    fun createCircle(
        circles: CircleRepository,
        circleAdmins: CircleAdminRepository,
        passwordHasher: PasswordHasher,
        idGenerator: IdGenerator,
        clock: Clock,
    ): CreateCircle = CreateCircleCommand(circles, circleAdmins, passwordHasher, idGenerator, clock)

    @Bean
    fun listCircles(circles: CircleRepository): ListCircles = ListCirclesCommand(circles)

    @Bean
    fun viewCircle(circles: CircleRepository, circleAccessPolicy: CircleAccessPolicy): ViewCircle =
        ViewCircleCommand(circles, circleAccessPolicy)

    @Bean
    fun renameCircle(circles: CircleRepository, circleAccessPolicy: CircleAccessPolicy): RenameCircle =
        RenameCircleCommand(circles, circleAccessPolicy)

    @Bean
    fun setSharedLoginPassword(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        passwordHasher: PasswordHasher,
    ): SetSharedLoginPassword = SetSharedLoginPasswordCommand(circles, circleAccessPolicy, passwordHasher)
}
