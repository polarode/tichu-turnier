package mittag.core.application.usecase

import auth.FailedAttemptLimiter
import mittag.core.application.api.AddPlayer
import mittag.core.application.api.AuthenticateCircleSession
import mittag.core.application.api.AuthenticateSession
import mittag.core.application.api.BootstrapOwner
import mittag.core.application.api.CreateCircle
import mittag.core.application.api.GetLatestPlay
import mittag.core.application.api.GetRecentPlays
import mittag.core.application.api.GetRunningPlays
import mittag.core.application.api.ListCircles
import mittag.core.application.api.ListPlayers
import mittag.core.application.api.LoginAccount
import mittag.core.application.api.LoginToCircle
import mittag.core.application.api.LogoutAccount
import mittag.core.application.api.LogoutFromCircle
import mittag.core.application.api.RenameCircle
import mittag.core.application.api.SetSharedLoginPassword
import mittag.core.application.api.ViewCircle
import mittag.core.domain.AccountRepository
import mittag.core.domain.AccountSessionRepository
import mittag.core.domain.CircleAdminRepository
import mittag.core.domain.CircleMembershipRepository
import mittag.core.domain.CircleRepository
import mittag.core.domain.CircleSessionRepository
import mittag.core.domain.GameType
import mittag.core.domain.IdGenerator
import mittag.core.domain.PasswordHasher
import mittag.core.domain.PlayDetailsSource
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.core.domain.SessionTokens
import org.springframework.beans.factory.ObjectProvider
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
    @param:Value("\${app.auth.circle-session-ttl}") private val circleSessionTtl: Duration,
    @param:Value("\${app.auth.circle-login-rate-limit.max-failures:20}") private val circleLoginMaxFailures: Int,
    @param:Value("\${app.auth.circle-login-rate-limit.window:PT15M}") private val circleLoginWindow: Duration,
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

    /**
     * Its own limiter, built here rather than as a bean: a second [FailedAttemptLimiter] bean would make
     * the Owner login's injection by type ambiguous. Each Circle login counts per IP across all Circles.
     */
    @Bean
    fun loginToCircle(
        circles: CircleRepository,
        passwordHasher: PasswordHasher,
        circleSessions: CircleSessionRepository,
        sessionTokens: SessionTokens,
        logoutFromCircle: LogoutFromCircle,
        clock: Clock,
    ): LoginToCircle = LoginToCircleCommand(
        circles,
        passwordHasher,
        circleSessions,
        sessionTokens,
        FailedAttemptLimiter(clock, circleLoginMaxFailures, circleLoginWindow),
        logoutFromCircle,
        clock,
        circleSessionTtl,
    )

    @Bean
    fun logoutFromCircle(
        circleSessions: CircleSessionRepository,
        sessionTokens: SessionTokens,
    ): LogoutFromCircle = LogoutFromCircleCommand(circleSessions, sessionTokens)

    @Bean
    fun authenticateSession(
        sessions: AccountSessionRepository,
        accounts: AccountRepository,
        sessionTokens: SessionTokens,
        clock: Clock,
    ): AuthenticateSession =
        AuthenticateSessionCommand(sessions, accounts, sessionTokens, clock, sessionTtl, sessionRenewAfter)

    @Bean
    fun authenticateCircleSession(
        circleSessions: CircleSessionRepository,
        sessionTokens: SessionTokens,
        clock: Clock,
    ): AuthenticateCircleSession =
        AuthenticateCircleSessionCommand(circleSessions, sessionTokens, clock, circleSessionTtl, sessionRenewAfter)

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
    fun listPlayers(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
    ): ListPlayers = ListPlayersCommand(circles, circleAccessPolicy, players)

    /** The registry of the Game Types the games contribute as beans; an app with no game registers none. */
    @Bean
    fun gameTypes(registered: List<GameType>): GameTypes = GameTypes(registered)

    @Bean
    fun getLatestPlay(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        gameTypes: GameTypes,
        plays: PlayRepository,
        players: PlayerRepository,
    ): GetLatestPlay = GetLatestPlayCommand(circles, circleAccessPolicy, gameTypes, plays, players)

    /**
     * Takes the sources through an [ObjectProvider], so an app with no Game Type contributing details still starts:
     * a plain List parameter would fail when there are no beans of its type.
     */
    @Bean
    fun getRecentPlays(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        plays: PlayRepository,
        players: PlayerRepository,
        detailSources: ObjectProvider<PlayDetailsSource>,
    ): GetRecentPlays = GetRecentPlaysCommand(circles, circleAccessPolicy, plays, players, detailSources.orderedStream().toList())

    /** Same sources and access as [getRecentPlays]; the running list has no limit. */
    @Bean
    fun getRunningPlays(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        plays: PlayRepository,
        players: PlayerRepository,
        detailSources: ObjectProvider<PlayDetailsSource>,
    ): GetRunningPlays = GetRunningPlaysCommand(circles, circleAccessPolicy, plays, players, detailSources.orderedStream().toList())

    @Bean
    fun addPlayer(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
        memberships: CircleMembershipRepository,
        idGenerator: IdGenerator,
        clock: Clock,
    ): AddPlayer = AddPlayerCommand(circles, circleAccessPolicy, players, memberships, idGenerator, clock)

    @Bean
    fun setSharedLoginPassword(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        passwordHasher: PasswordHasher,
        circleSessions: CircleSessionRepository,
    ): SetSharedLoginPassword = SetSharedLoginPasswordCommand(circles, circleAccessPolicy, passwordHasher, circleSessions)
}
