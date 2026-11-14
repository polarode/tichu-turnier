package turnier.infra.rest.web

import turnier.application.api.AuthenticatedAdmin
import turnier.application.api.CreateTournament
import turnier.application.api.DeleteTournament
import turnier.application.api.FinishTournament
import turnier.application.api.GetTournament
import turnier.application.api.ListTournaments
import turnier.application.api.GetStandings
import turnier.application.api.GetStatistics
import turnier.application.api.ListRounds
import turnier.application.api.PublishTournament
import turnier.application.api.SetPublicVisibility
import turnier.application.api.SetShuffledTables
import turnier.application.api.SetTotalRounds
import turnier.application.api.StartNextRound
import turnier.application.api.StartTournament
import turnier.application.api.TournamentWriteRequest
import turnier.application.api.TournamentWriteSettings
import turnier.application.api.UpdateTournament
import turnier.domain.AdminUserId
import turnier.domain.TournamentId
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * Driving adapter. Depends only on the inbound-port interfaces, which are injected
 * by [turnier.infra.rest.RestConfiguration]. No @Autowired; this is a
 * plain class constructed as a bean.
 *
 * Every method takes the authenticated admin from the security context and passes
 * that id to the use case; the owner is never read from the request, so a caller
 * cannot claim another admin's data.
 */
@RestController
@RequestMapping("/api/tournaments")
class TournamentController(
    private val createTournament: CreateTournament,
    private val listTournaments: ListTournaments,
    private val getTournament: GetTournament,
    private val updateTournament: UpdateTournament,
    private val deleteTournament: DeleteTournament,
    private val startTournament: StartTournament,
    private val listRounds: ListRounds,
    private val getStandings: GetStandings,
    private val getStatistics: GetStatistics,
    private val setTotalRounds: SetTotalRounds,
    private val setShuffledTables: SetShuffledTables,
    private val startNextRound: StartNextRound,
    private val finishTournament: FinishTournament,
    private val publishTournament: PublishTournament,
    private val setPublicVisibility: SetPublicVisibility,
) {

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @Valid @RequestBody body: TournamentWriteRequestBody,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): TournamentResponse {
        val created = createTournament.create(body.toWriteRequest(), principal.adminUserId)
        return viewOf(created.id, principal.adminUserId)
    }

    @GetMapping
    fun list(@AuthenticationPrincipal principal: AuthenticatedAdmin): List<TournamentResponse> =
        listTournaments.list(principal.adminUserId).map(TournamentResponse::from)

    @GetMapping("/{id}")
    fun get(
        @PathVariable id: String,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): TournamentResponse = TournamentResponse.from(getTournament.get(TournamentId(id), principal.adminUserId))

    @PostMapping("/{id}/start")
    fun start(
        @PathVariable id: String,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): StartedTournamentResponse {
        val started = startTournament.start(TournamentId(id), principal.adminUserId)
        return StartedTournamentResponse.from(viewOf(started.tournament.id, principal.adminUserId), started)
    }

    @GetMapping("/{id}/rounds")
    fun rounds(
        @PathVariable id: String,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): List<RoundResponse> = listRounds.list(TournamentId(id), principal.adminUserId).map(RoundResponse::fromOverview)

    /** Starts the next round, drawn from the current standings; answers the new round. */
    @PostMapping("/{id}/rounds")
    fun startNextRound(
        @PathVariable id: String,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): RoundResponse = RoundResponse.from(startNextRound.start(TournamentId(id), principal.adminUserId))

    /** Admin-only: teams and the public never see standings before the results are published. */
    @GetMapping("/{id}/standings")
    fun standings(
        @PathVariable id: String,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): List<StandingsEntryResponse> =
        getStandings.get(TournamentId(id), principal.adminUserId).entries.map(StandingsEntryResponse::from)

    /** The organizer's statistics at any time after setup: every team's statistics, highlights and trends. */
    @GetMapping("/{id}/statistics")
    fun statistics(
        @PathVariable id: String,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): TournamentStatisticsResponse =
        TournamentStatisticsResponse.from(getStatistics.get(TournamentId(id), principal.adminUserId))

    /** Finishes the tournament once every Total Round is played and the last round is complete. */
    @PostMapping("/{id}/finish")
    fun finish(
        @PathVariable id: String,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): TournamentResponse {
        finishTournament.finish(TournamentId(id), principal.adminUserId)
        return viewOf(TournamentId(id), principal.adminUserId)
    }

    /** Publishes the completed tournament's results, opening the Final Ranking to the teams. */
    @PostMapping("/{id}/publish")
    fun publish(
        @PathVariable id: String,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): TournamentResponse {
        publishTournament.publish(TournamentId(id), principal.adminUserId)
        return viewOf(TournamentId(id), principal.adminUserId)
    }

    /** Changes only the Total Rounds — the one setting still adjustable while active. */
    @PutMapping("/{id}/total-rounds")
    fun totalRounds(
        @PathVariable id: String,
        @Valid @RequestBody body: TotalRoundsRequestBody,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): TournamentResponse {
        setTotalRounds.set(TournamentId(id), body.totalRounds, principal.adminUserId)
        return viewOf(TournamentId(id), principal.adminUserId)
    }

    /** Switches Shuffled Tables on or off; allowed in setup and active, refused once finished. */
    @PutMapping("/{id}/shuffled-tables")
    fun shuffledTables(
        @PathVariable id: String,
        @Valid @RequestBody body: ShuffledTablesRequestBody,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): TournamentResponse {
        setShuffledTables.set(TournamentId(id), body.shuffledTables, principal.adminUserId)
        return viewOf(TournamentId(id), principal.adminUserId)
    }

    /** Switches public visibility on or off; allowed in every Tournament Status. */
    @PutMapping("/{id}/public-visibility")
    fun publicVisibility(
        @PathVariable id: String,
        @RequestBody body: PublicVisibilityRequestBody,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): TournamentResponse {
        setPublicVisibility.set(TournamentId(id), body.publicVisibility, principal.adminUserId)
        return viewOf(TournamentId(id), principal.adminUserId)
    }

    @PutMapping("/{id}")
    fun update(
        @PathVariable id: String,
        @Valid @RequestBody body: TournamentWriteRequestBody,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ): TournamentResponse {
        updateTournament.update(TournamentId(id), body.toWriteRequest(), principal.adminUserId)
        return viewOf(TournamentId(id), principal.adminUserId)
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(
        @PathVariable id: String,
        @AuthenticationPrincipal principal: AuthenticatedAdmin,
    ) {
        deleteTournament.delete(TournamentId(id), principal.adminUserId)
    }

    /**
     * The caller's view of a tournament after a mutation. The write use cases answer a bare
     * tournament, so one extra read keeps the organizer-role rule in the use case.
     */
    private fun viewOf(id: TournamentId, caller: AdminUserId): TournamentResponse =
        TournamentResponse.from(getTournament.get(id, caller))

    /** One wire-body -> application-payload mapping, shared by create and update. */
    private fun TournamentWriteRequestBody.toWriteRequest(): TournamentWriteRequest =
        TournamentWriteRequest(
            name = name,
            description = description,
            maxTeams = maxTeams,
            settings = TournamentWriteSettings(
                grandTichuBonus = settings.grandTichuBonus,
                doubleWinBonus = settings.doubleWinBonus,
                totalRounds = settings.totalRounds,
            ),
        )
}
