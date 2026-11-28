package turnier.infra.rest

import turnier.application.api.AddCoOrganizer
import turnier.application.api.ApproveAdmin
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
import turnier.application.api.ListTeams
import turnier.application.api.ListPublicTournaments
import turnier.application.api.ListTournaments
import turnier.application.api.PublishTournament
import turnier.application.api.RecordGame
import turnier.application.api.ReactivateAdmin
import turnier.application.api.RejectAdmin
import turnier.application.api.RemoveCoOrganizer
import turnier.application.api.RevokeInvite
import turnier.application.api.RevealTeamAccessLink
import turnier.application.api.RotateTeamAccessLink
import turnier.application.api.RevokeTeamAccessLink
import turnier.application.api.UpdateTeam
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
import turnier.application.api.UndoWithdrawal
import turnier.application.api.WithdrawTeam
import turnier.infra.events.SseTournamentEventBroadcaster
import turnier.infra.rest.web.AdminController
import turnier.infra.rest.web.AuthController
import turnier.infra.rest.web.FinalRankingController
import turnier.infra.rest.web.GameController
import turnier.infra.rest.web.GameCorrectionController
import turnier.infra.rest.web.PublicTournamentController
import turnier.infra.rest.web.PublicTournamentEventsController
import turnier.infra.rest.web.InviteController
import turnier.infra.rest.web.OrganizersController
import turnier.infra.rest.web.SessionCookieFactory
import turnier.infra.rest.web.TeamAuthController
import turnier.infra.rest.web.TeamController
import turnier.infra.rest.web.TeamEventsController
import turnier.infra.rest.web.TableConfirmationController
import turnier.infra.rest.web.TeamScoringController
import turnier.infra.rest.web.TeamWithdrawalController
import turnier.infra.rest.web.TournamentController
import turnier.infra.rest.web.TournamentEventsController
import turnier.infra.rest.web.WebControllerAdvice
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Duration

/**
 * Wires the web adapters as beans. Controllers receive inbound ports as
 * constructor args, resolved from the beans declared in UseCaseConfiguration.
 */
@Configuration
class RestConfiguration(
    @param:Value("\${app.auth.session-cookie-name}") private val sessionCookieName: String,
    @param:Value("\${app.auth.session-cookie-secure}") private val sessionCookieSecure: Boolean,
    @param:Value("\${app.auth.session-ttl}") private val sessionTtl: Duration,
    @param:Value("\${app.auth.team-session-cookie-name}") private val teamSessionCookieName: String,
    @param:Value("\${app.auth.team-session-ttl}") private val teamSessionTtl: Duration,
    @param:Value("\${app.frontend-url}") private val frontendUrl: String,
) {

    @Bean
    fun tournamentController(
        createTournament: CreateTournament,
        listTournaments: ListTournaments,
        getTournament: GetTournament,
        updateTournament: UpdateTournament,
        deleteTournament: DeleteTournament,
        startTournament: StartTournament,
        listRounds: ListRounds,
        getStandings: GetStandings,
        getStatistics: GetStatistics,
        setTotalRounds: SetTotalRounds,
        setShuffledTables: SetShuffledTables,
        startNextRound: StartNextRound,
        finishTournament: FinishTournament,
        publishTournament: PublishTournament,
        setPublicVisibility: SetPublicVisibility,
    ): TournamentController = TournamentController(
        createTournament,
        listTournaments,
        getTournament,
        updateTournament,
        deleteTournament,
        startTournament,
        listRounds,
        getStandings,
        getStatistics,
        setTotalRounds,
        setShuffledTables,
        startNextRound,
        finishTournament,
        publishTournament,
        setPublicVisibility,
    )

    @Bean
    fun organizersController(
        listOrganizers: ListOrganizers,
        addCoOrganizer: AddCoOrganizer,
        removeCoOrganizer: RemoveCoOrganizer,
    ): OrganizersController = OrganizersController(listOrganizers, addCoOrganizer, removeCoOrganizer)

    @Bean
    fun tournamentEventsController(
        getTournament: GetTournament,
        tournamentEventBroadcaster: SseTournamentEventBroadcaster,
    ): TournamentEventsController = TournamentEventsController(getTournament, tournamentEventBroadcaster)

    @Bean
    fun teamEventsController(tournamentEventBroadcaster: SseTournamentEventBroadcaster): TeamEventsController =
        TeamEventsController(tournamentEventBroadcaster)

    @Bean
    fun teamController(
        createTeam: CreateTeam,
        listTeams: ListTeams,
        getTeam: GetTeam,
        updateTeam: UpdateTeam,
        deleteTeam: DeleteTeam,
        revealTeamAccessLink: RevealTeamAccessLink,
        rotateTeamAccessLink: RotateTeamAccessLink,
        revokeTeamAccessLink: RevokeTeamAccessLink,
    ): TeamController = TeamController(
        createTeam,
        listTeams,
        getTeam,
        updateTeam,
        deleteTeam,
        revealTeamAccessLink,
        rotateTeamAccessLink,
        revokeTeamAccessLink,
        frontendUrl,
    )

    @Bean
    fun adminSessionCookieFactory(): SessionCookieFactory =
        SessionCookieFactory(sessionCookieName, sessionCookieSecure, sessionTtl)

    @Bean
    fun teamSessionCookieFactory(): SessionCookieFactory =
        SessionCookieFactory(teamSessionCookieName, sessionCookieSecure, teamSessionTtl)

    @Bean
    fun publicTournamentController(
        listPublicTournaments: ListPublicTournaments,
        getPublicTournament: GetPublicTournament,
        getPublicStatistics: GetPublicStatistics,
    ): PublicTournamentController =
        PublicTournamentController(listPublicTournaments, getPublicTournament, getPublicStatistics)

    @Bean
    fun publicTournamentEventsController(
        checkPublicTournamentVisible: CheckPublicTournamentVisible,
        tournamentEventBroadcaster: SseTournamentEventBroadcaster,
    ): PublicTournamentEventsController =
        PublicTournamentEventsController(checkPublicTournamentVisible, tournamentEventBroadcaster)

    @Bean
    fun gameController(recordGame: RecordGame): GameController = GameController(recordGame)

    @Bean
    fun gameCorrectionController(correctGame: CorrectGame): GameCorrectionController =
        GameCorrectionController(correctGame)

    @Bean
    fun teamWithdrawalController(
        withdrawTeam: WithdrawTeam,
        undoWithdrawal: UndoWithdrawal,
    ): TeamWithdrawalController = TeamWithdrawalController(withdrawTeam, undoWithdrawal)

    @Bean
    fun teamScoringController(getTeamScoring: GetTeamScoring): TeamScoringController =
        TeamScoringController(getTeamScoring)

    @Bean
    fun finalRankingController(getFinalRanking: GetFinalRanking): FinalRankingController =
        FinalRankingController(getFinalRanking)

    @Bean
    fun tableConfirmationController(confirmTable: ConfirmTable): TableConfirmationController =
        TableConfirmationController(confirmTable)

    @Bean
    fun authController(
        registerAdmin: RegisterAdmin,
        loginAdmin: LoginAdmin,
        refreshSession: RefreshSession,
        logoutAdmin: LogoutAdmin,
        adminSessionCookieFactory: SessionCookieFactory,
    ): AuthController =
        AuthController(registerAdmin, loginAdmin, refreshSession, logoutAdmin, adminSessionCookieFactory)

    @Bean
    fun teamAuthController(
        exchangeTeamAccess: ExchangeTeamAccess,
        getOwnTeam: GetOwnTeam,
        teamSessionCookieFactory: SessionCookieFactory,
    ): TeamAuthController =
        TeamAuthController(exchangeTeamAccess, getOwnTeam, teamSessionCookieFactory)

    @Bean
    fun adminController(
        listAdmins: ListAdmins,
        listAllTournaments: ListAllTournaments,
        approveAdmin: ApproveAdmin,
        rejectAdmin: RejectAdmin,
        disableAdmin: DisableAdmin,
        reactivateAdmin: ReactivateAdmin,
    ): AdminController =
        AdminController(listAdmins, listAllTournaments, approveAdmin, rejectAdmin, disableAdmin, reactivateAdmin)

    @Bean
    fun inviteController(
        createInvite: CreateInvite,
        listInvites: ListInvites,
        revokeInvite: RevokeInvite,
    ): InviteController = InviteController(createInvite, listInvites, revokeInvite, frontendUrl)

    @Bean
    fun webControllerAdvice(): WebControllerAdvice = WebControllerAdvice()
}
