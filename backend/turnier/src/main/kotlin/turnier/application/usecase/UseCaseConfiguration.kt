package turnier.application.usecase

import auth.FailedAttemptLimiter
import turnier.application.api.AddCoOrganizer
import turnier.application.api.ApproveAdmin
import turnier.application.api.AuthenticateSession
import turnier.application.api.AuthenticateTeamSession
import turnier.application.api.BootstrapOwner
import turnier.application.api.CheckPublicTournamentVisible
import turnier.application.api.ConfirmTable
import turnier.application.api.CorrectGame
import turnier.application.api.CreateInvite
import turnier.application.api.CreateTeam
import turnier.application.api.CreateTournament
import turnier.application.api.DeleteTeam
import turnier.application.api.DeleteTournament
import turnier.application.api.DisableAdmin
import turnier.application.api.ExchangeTeamAccess
import turnier.application.api.FinishTournament
import turnier.application.api.GetFinalRanking
import turnier.application.api.GetOwnTeam
import turnier.application.api.GetPublicStatistics
import turnier.application.api.GetPublicTournament
import turnier.application.api.GetTeam
import turnier.application.api.GetTeamScoring
import turnier.application.api.GetTournament
import turnier.application.api.ListAdmins
import turnier.application.api.ListAllTournaments
import turnier.application.api.ListOrganizers
import turnier.application.api.ListInvites
import turnier.application.api.ListPublicTournaments
import turnier.application.api.ListTeams
import turnier.application.api.ListTournaments
import turnier.application.api.PublishTournament
import turnier.application.api.RecordGame
import turnier.application.api.ReactivateAdmin
import turnier.application.api.RejectAdmin
import turnier.application.api.RemoveCoOrganizer
import turnier.application.api.RevokeInvite
import turnier.application.api.UpdateTeam
import turnier.application.api.UndoWithdrawal
import turnier.application.api.UpdateTournament
import turnier.application.api.LoginAdmin
import turnier.application.api.LogoutAdmin
import turnier.application.api.RefreshSession
import turnier.application.api.RegisterAdmin
import turnier.application.api.GetStandings
import turnier.application.api.GetStatistics
import turnier.application.api.ListRounds
import turnier.application.api.SetPublicVisibility
import turnier.application.api.SetShuffledTables
import turnier.application.api.SetTotalRounds
import turnier.application.api.StartNextRound
import turnier.application.api.StartTournament
import turnier.application.api.WithdrawTeam
import turnier.domain.AdminInviteRepository
import turnier.domain.AdminSessionRepository
import turnier.domain.AdminUserRepository
import turnier.domain.CoOrganizerRepository
import turnier.domain.GameRepository
import turnier.domain.IdGenerator
import turnier.domain.PasswordHasher
import turnier.domain.RoundRepository
import turnier.domain.TableConfirmationRepository
import turnier.domain.SessionTokens
import turnier.domain.TeamRepository
import turnier.domain.TeamSessionRepository
import turnier.domain.TeamTokenRepository
import turnier.domain.TournamentEvents
import turnier.domain.TournamentRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock
import java.time.Duration
import kotlin.random.Random

/**
 * The only place use cases are turned into beans. They remain plain classes;
 * their dependencies (ports) are injected here as constructor arguments, which
 * Spring resolves from other beans. No @Service / @Autowired anywhere.
 */
@Configuration
class UseCaseConfiguration(
    @param:Value("\${app.auth.session-ttl}") private val sessionTtl: Duration,
    @param:Value("\${app.auth.team-session-ttl}") private val teamSessionTtl: Duration,
    @param:Value("\${app.auth.invite-ttl}") private val inviteTtl: Duration,
    @param:Value("\${app.auth.exchange-rate-limit.max-failures:5}") private val exchangeMaxFailures: Int,
    @param:Value("\${app.auth.exchange-rate-limit.window:PT15M}") private val exchangeWindow: Duration,
    @param:Value("\${app.auth.login-rate-limit.max-failures:5}") private val loginMaxFailures: Int,
    @param:Value("\${app.auth.login-rate-limit.window:PT15M}") private val loginWindow: Duration,
    @param:Value("\${app.auth.owner.email:}") private val ownerEmail: String,
    @param:Value("\${app.auth.owner.password-hash:}") private val ownerPasswordHash: String,
) {

    @Bean
    fun tournamentAccess(
        tournamentRepository: TournamentRepository,
        coOrganizerRepository: CoOrganizerRepository,
        adminUserRepository: AdminUserRepository,
    ): TournamentAccess = TournamentAccess(tournamentRepository, coOrganizerRepository, adminUserRepository)

    @Bean
    fun listOrganizers(
        tournamentAccess: TournamentAccess,
        coOrganizerRepository: CoOrganizerRepository,
        adminUserRepository: AdminUserRepository,
    ): ListOrganizers = ListOrganizersQuery(tournamentAccess, coOrganizerRepository, adminUserRepository)

    @Bean
    fun addCoOrganizer(
        tournamentAccess: TournamentAccess,
        coOrganizerRepository: CoOrganizerRepository,
        adminUserRepository: AdminUserRepository,
        clock: Clock,
        tournamentEvents: TournamentEvents,
    ): AddCoOrganizer =
        AddCoOrganizerCommand(tournamentAccess, coOrganizerRepository, adminUserRepository, clock, tournamentEvents)

    @Bean
    fun removeCoOrganizer(
        tournamentAccess: TournamentAccess,
        coOrganizerRepository: CoOrganizerRepository,
        tournamentEvents: TournamentEvents,
    ): RemoveCoOrganizer = RemoveCoOrganizerCommand(tournamentAccess, coOrganizerRepository, tournamentEvents)

    @Bean
    fun startTournament(
        tournamentRepository: TournamentRepository,
        tournamentAccess: TournamentAccess,
        teamRepository: TeamRepository,
        roundRepository: RoundRepository,
        idGenerator: IdGenerator,
        random: Random,
        clock: Clock,
        tournamentEvents: TournamentEvents,
    ): StartTournament =
        StartTournamentCommand(
            tournamentRepository, tournamentAccess, teamRepository, roundRepository, idGenerator, random, clock, tournamentEvents,
        )

    @Bean
    fun playedRoundsReader(
        roundRepository: RoundRepository,
        gameRepository: GameRepository,
        confirmationRepository: TableConfirmationRepository,
        teamRepository: TeamRepository,
    ): PlayedRoundsReader = PlayedRoundsReader(roundRepository, gameRepository, confirmationRepository, teamRepository)

    @Bean
    fun startNextRound(
        tournamentRepository: TournamentRepository,
        tournamentAccess: TournamentAccess,
        teamRepository: TeamRepository,
        roundRepository: RoundRepository,
        playedRoundsReader: PlayedRoundsReader,
        idGenerator: IdGenerator,
        random: Random,
        tournamentEvents: TournamentEvents,
    ): StartNextRound =
        StartNextRoundCommand(
            tournamentRepository, tournamentAccess, teamRepository, roundRepository, playedRoundsReader, idGenerator, random, tournamentEvents,
        )

    @Bean
    fun finishTournament(
        tournamentRepository: TournamentRepository,
        tournamentAccess: TournamentAccess,
        playedRoundsReader: PlayedRoundsReader,
        clock: Clock,
        tournamentEvents: TournamentEvents,
    ): FinishTournament = FinishTournamentCommand(tournamentRepository, tournamentAccess, playedRoundsReader, clock, tournamentEvents)

    @Bean
    fun publishTournament(
        tournamentRepository: TournamentRepository,
        tournamentAccess: TournamentAccess,
        clock: Clock,
        tournamentEvents: TournamentEvents,
    ): PublishTournament = PublishTournamentCommand(tournamentRepository, tournamentAccess, clock, tournamentEvents)

    @Bean
    fun listRounds(
        tournamentAccess: TournamentAccess,
        roundRepository: RoundRepository,
        gameRepository: GameRepository,
        confirmationRepository: TableConfirmationRepository,
        teamRepository: TeamRepository,
    ): ListRounds = ListRoundsQuery(tournamentAccess, roundRepository, gameRepository, confirmationRepository, teamRepository)

    @Bean
    fun getStandings(
        tournamentAccess: TournamentAccess,
        teamRepository: TeamRepository,
        playedRoundsReader: PlayedRoundsReader,
    ): GetStandings = GetStandingsQuery(tournamentAccess, teamRepository, playedRoundsReader)

    @Bean
    fun getStatistics(
        tournamentAccess: TournamentAccess,
        teamRepository: TeamRepository,
        playedRoundsReader: PlayedRoundsReader,
    ): GetStatistics = GetStatisticsQuery(tournamentAccess, teamRepository, playedRoundsReader)

    @Bean
    fun getFinalRanking(
        tournamentRepository: TournamentRepository,
        teamRepository: TeamRepository,
        playedRoundsReader: PlayedRoundsReader,
    ): GetFinalRanking = GetFinalRankingQuery(tournamentRepository, teamRepository, playedRoundsReader)

    @Bean
    fun setTotalRounds(
        tournamentRepository: TournamentRepository,
        tournamentAccess: TournamentAccess,
        roundRepository: RoundRepository,
        clock: Clock,
        tournamentEvents: TournamentEvents,
    ): SetTotalRounds = SetTotalRoundsCommand(tournamentRepository, tournamentAccess, roundRepository, clock, tournamentEvents)

    @Bean
    fun setShuffledTables(
        tournamentRepository: TournamentRepository,
        tournamentAccess: TournamentAccess,
        clock: Clock,
        tournamentEvents: TournamentEvents,
    ): SetShuffledTables = SetShuffledTablesCommand(tournamentRepository, tournamentAccess, clock, tournamentEvents)

    @Bean
    fun setPublicVisibility(
        tournamentRepository: TournamentRepository,
        tournamentAccess: TournamentAccess,
        clock: Clock,
        tournamentEvents: TournamentEvents,
    ): SetPublicVisibility = SetPublicVisibilityCommand(tournamentRepository, tournamentAccess, clock, tournamentEvents)

    @Bean
    fun recordGame(
        tournamentRepository: TournamentRepository,
        roundRepository: RoundRepository,
        teamRepository: TeamRepository,
        gameRepository: GameRepository,
        confirmationRepository: TableConfirmationRepository,
        tournamentEvents: TournamentEvents,
    ): RecordGame =
        RecordGameCommand(
            tournamentRepository, roundRepository, teamRepository, gameRepository, confirmationRepository,
            tournamentEvents,
        )

    @Bean
    fun correctGame(
        tournamentRepository: TournamentRepository,
        tournamentAccess: TournamentAccess,
        roundRepository: RoundRepository,
        teamRepository: TeamRepository,
        gameRepository: GameRepository,
        confirmationRepository: TableConfirmationRepository,
        clock: Clock,
        tournamentEvents: TournamentEvents,
    ): CorrectGame =
        CorrectGameCommand(
            tournamentRepository, tournamentAccess, roundRepository, teamRepository, gameRepository,
            confirmationRepository, clock, tournamentEvents,
        )

    @Bean
    fun withdrawTeam(
        tournamentRepository: TournamentRepository,
        tournamentAccess: TournamentAccess,
        roundRepository: RoundRepository,
        teamRepository: TeamRepository,
        clock: Clock,
        tournamentEvents: TournamentEvents,
    ): WithdrawTeam =
        WithdrawTeamCommand(tournamentRepository, tournamentAccess, roundRepository, teamRepository, clock, tournamentEvents)

    @Bean
    fun undoWithdrawal(
        tournamentRepository: TournamentRepository,
        tournamentAccess: TournamentAccess,
        roundRepository: RoundRepository,
        teamRepository: TeamRepository,
        gameRepository: GameRepository,
        confirmationRepository: TableConfirmationRepository,
        tournamentEvents: TournamentEvents,
    ): UndoWithdrawal =
        UndoWithdrawalCommand(
            tournamentRepository, tournamentAccess, roundRepository, teamRepository, gameRepository,
            confirmationRepository, tournamentEvents,
        )

    @Bean
    fun confirmTable(
        tournamentRepository: TournamentRepository,
        roundRepository: RoundRepository,
        teamRepository: TeamRepository,
        gameRepository: GameRepository,
        confirmationRepository: TableConfirmationRepository,
        clock: Clock,
        tournamentEvents: TournamentEvents,
    ): ConfirmTable =
        ConfirmTableCommand(
            roundRepository, tournamentRepository, teamRepository, gameRepository, confirmationRepository, clock,
            tournamentEvents,
        )

    @Bean
    fun random(): Random = Random.Default

    @Bean
    fun clock(): Clock = Clock.systemUTC()

    @Bean
    fun bootstrapOwner(
        adminUsers: AdminUserRepository,
        idGenerator: IdGenerator,
        clock: Clock,
    ): BootstrapOwner = BootstrapOwnerCommand(adminUsers, idGenerator, clock, ownerEmail, ownerPasswordHash)

    @Bean
    fun createTournament(
        repository: TournamentRepository,
        idGenerator: IdGenerator,
        clock: Clock,
    ): CreateTournament = CreateTournamentCommand(repository, idGenerator, clock)

    @Bean
    fun listTournaments(
        repository: TournamentRepository,
        coOrganizerRepository: CoOrganizerRepository,
        adminUserRepository: AdminUserRepository,
    ): ListTournaments = ListTournamentsQuery(repository, coOrganizerRepository, adminUserRepository)

    @Bean
    fun listAllTournaments(
        tournamentRepository: TournamentRepository,
        adminUserRepository: AdminUserRepository,
    ): ListAllTournaments = ListAllTournamentsQuery(tournamentRepository, adminUserRepository)

    @Bean
    fun getTournament(tournamentAccess: TournamentAccess, adminUserRepository: AdminUserRepository): GetTournament =
        GetTournamentQuery(tournamentAccess, adminUserRepository)

    @Bean
    fun updateTournament(
        repository: TournamentRepository,
        tournamentAccess: TournamentAccess,
        teamRepository: TeamRepository,
        clock: Clock,
    ): UpdateTournament = UpdateTournamentCommand(repository, tournamentAccess, teamRepository, clock)

    @Bean
    fun deleteTournament(
        repository: TournamentRepository,
        tournamentAccess: TournamentAccess,
    ): DeleteTournament = DeleteTournamentCommand(repository, tournamentAccess)

    @Bean
    fun createTeam(
        tournamentAccess: TournamentAccess,
        teamRepository: TeamRepository,
        teamTokenRepository: TeamTokenRepository,
        sessionTokens: SessionTokens,
        idGenerator: IdGenerator,
        clock: Clock,
    ): CreateTeam =
        CreateTeamCommand(tournamentAccess, teamRepository, teamTokenRepository, sessionTokens, idGenerator, clock)

    @Bean
    fun listTeams(tournamentAccess: TournamentAccess, teamRepository: TeamRepository): ListTeams =
        ListTeamsQuery(tournamentAccess, teamRepository)

    @Bean
    fun listPublicTournaments(tournamentRepository: TournamentRepository, teamRepository: TeamRepository): ListPublicTournaments =
        ListPublicTournamentsQuery(tournamentRepository, teamRepository)

    @Bean
    fun getPublicTournament(
        tournamentRepository: TournamentRepository,
        teamRepository: TeamRepository,
        playedRoundsReader: PlayedRoundsReader,
    ): GetPublicTournament = GetPublicTournamentQuery(tournamentRepository, teamRepository, playedRoundsReader)

    @Bean
    fun getPublicStatistics(
        tournamentRepository: TournamentRepository,
        teamRepository: TeamRepository,
        playedRoundsReader: PlayedRoundsReader,
    ): GetPublicStatistics = GetPublicStatisticsQuery(tournamentRepository, teamRepository, playedRoundsReader)

    @Bean
    fun checkPublicTournamentVisible(tournamentRepository: TournamentRepository): CheckPublicTournamentVisible =
        CheckPublicTournamentVisibleQuery(tournamentRepository)

    @Bean
    fun getTeam(tournamentAccess: TournamentAccess, teamRepository: TeamRepository): GetTeam =
        GetTeamQuery(tournamentAccess, teamRepository)

    @Bean
    fun updateTeam(tournamentAccess: TournamentAccess, teamRepository: TeamRepository): UpdateTeam =
        UpdateTeamCommand(tournamentAccess, teamRepository)

    @Bean
    fun deleteTeam(
        tournamentAccess: TournamentAccess,
        teamRepository: TeamRepository,
        teamTokenRepository: TeamTokenRepository,
    ): DeleteTeam = DeleteTeamCommand(tournamentAccess, teamRepository, teamTokenRepository)

    @Bean
    fun teamSessionIssuer(
        teamSessions: TeamSessionRepository,
        sessionTokens: SessionTokens,
        idGenerator: IdGenerator,
    ): TeamSessionIssuer = TeamSessionIssuer(teamSessions, sessionTokens, idGenerator, teamSessionTtl)

    @Bean
    fun exchangeTeamAccess(
        teamTokens: TeamTokenRepository,
        teamRepository: TeamRepository,
        tournamentRepository: TournamentRepository,
        sessionTokens: SessionTokens,
        teamSessionIssuer: TeamSessionIssuer,
        clock: Clock,
    ): ExchangeTeamAccess =
        ExchangeTeamAccessCommand(teamTokens, teamRepository, tournamentRepository, sessionTokens, teamSessionIssuer, exchangeRateLimiter(), clock)

    @Bean
    fun authenticateTeamSession(
        teamSessions: TeamSessionRepository,
        teamRepository: TeamRepository,
        sessionTokens: SessionTokens,
        clock: Clock,
    ): AuthenticateTeamSession =
        AuthenticateTeamSessionQuery(teamSessions, teamRepository, sessionTokens, clock)

    @Bean
    fun getOwnTeam(teamRepository: TeamRepository, tournamentRepository: TournamentRepository): GetOwnTeam =
        GetOwnTeamQuery(teamRepository, tournamentRepository)

    @Bean
    fun getTeamScoring(
        tournamentRepository: TournamentRepository,
        roundRepository: RoundRepository,
        teamRepository: TeamRepository,
        gameRepository: GameRepository,
        confirmationRepository: TableConfirmationRepository,
    ): GetTeamScoring =
        GetTeamScoringQuery(tournamentRepository, roundRepository, teamRepository, gameRepository, confirmationRepository)

    @Bean
    fun adminSessionIssuer(
        sessions: AdminSessionRepository,
        sessionTokens: SessionTokens,
        idGenerator: IdGenerator,
    ): AdminSessionIssuer = AdminSessionIssuer(sessions, sessionTokens, idGenerator, sessionTtl)

    @Bean
    fun registerAdmin(
        adminUsers: AdminUserRepository,
        adminInvites: AdminInviteRepository,
        passwordHasher: PasswordHasher,
        sessionTokens: SessionTokens,
        idGenerator: IdGenerator,
        clock: Clock,
    ): RegisterAdmin =
        RegisterAdminCommand(adminUsers, adminInvites, passwordHasher, sessionTokens, idGenerator, clock)

    @Bean
    fun authenticateSession(
        sessions: AdminSessionRepository,
        adminUsers: AdminUserRepository,
        sessionTokens: SessionTokens,
        clock: Clock,
    ): AuthenticateSession =
        AuthenticateSessionQuery(sessions, adminUsers, sessionTokens, clock)

    @Bean
    fun loginAdmin(
        adminUsers: AdminUserRepository,
        passwordHasher: PasswordHasher,
        sessionIssuer: AdminSessionIssuer,
        clock: Clock,
    ): LoginAdmin = LoginAdminCommand(adminUsers, passwordHasher, sessionIssuer, loginRateLimiter(), clock)

    @Bean
    fun refreshSession(
        sessions: AdminSessionRepository,
        adminUsers: AdminUserRepository,
        sessionTokens: SessionTokens,
        sessionIssuer: AdminSessionIssuer,
        clock: Clock,
    ): RefreshSession =
        RefreshSessionCommand(sessions, adminUsers, sessionTokens, sessionIssuer, clock)

    @Bean
    fun logoutAdmin(
        sessions: AdminSessionRepository,
        sessionTokens: SessionTokens,
    ): LogoutAdmin = LogoutAdminCommand(sessions, sessionTokens)

    @Bean
    fun listAdmins(adminUsers: AdminUserRepository): ListAdmins = ListAdminsQuery(adminUsers)

    @Bean
    fun approveAdmin(adminUsers: AdminUserRepository, clock: Clock): ApproveAdmin =
        ApproveAdminCommand(adminUsers, clock)

    @Bean
    fun rejectAdmin(adminUsers: AdminUserRepository): RejectAdmin = RejectAdminCommand(adminUsers)

    @Bean
    fun disableAdmin(adminUsers: AdminUserRepository): DisableAdmin = DisableAdminCommand(adminUsers)

    @Bean
    fun reactivateAdmin(adminUsers: AdminUserRepository): ReactivateAdmin = ReactivateAdminCommand(adminUsers)

    @Bean
    fun createInvite(
        adminInvites: AdminInviteRepository,
        sessionTokens: SessionTokens,
        idGenerator: IdGenerator,
        clock: Clock,
    ): CreateInvite =
        CreateInviteCommand(adminInvites, sessionTokens, idGenerator, clock, inviteTtl)

    @Bean
    fun listInvites(adminInvites: AdminInviteRepository): ListInvites = ListInvitesQuery(adminInvites)

    @Bean
    fun revokeInvite(adminInvites: AdminInviteRepository): RevokeInvite = RevokeInviteCommand(adminInvites)

    @Bean
    fun exchangeRateLimiter(): FailedAttemptLimiter = FailedAttemptLimiter(clock(), exchangeMaxFailures, exchangeWindow)

    @Bean
    fun loginRateLimiter(): FailedAttemptLimiter = FailedAttemptLimiter(clock(), loginMaxFailures, loginWindow)

    @Bean
    fun manageTeamAccessLink(
        tournamentAccess: TournamentAccess,
        teamRepository: TeamRepository,
        teamTokenRepository: TeamTokenRepository,
        teamSessionRepository: TeamSessionRepository,
        sessionTokens: SessionTokens,
        clock: Clock,
    ): ManageTeamAccessLinkCommand =
        ManageTeamAccessLinkCommand(
            tournamentAccess,
            teamRepository,
            teamTokenRepository,
            teamSessionRepository,
            sessionTokens,
            clock,
        )
}
