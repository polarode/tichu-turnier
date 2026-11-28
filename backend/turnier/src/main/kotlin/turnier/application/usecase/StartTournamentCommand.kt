package turnier.application.usecase

import turnier.application.api.StartTournament
import turnier.application.api.StartedTournament
import turnier.domain.AdminUserId
import turnier.domain.IdGenerator
import turnier.domain.Round
import turnier.domain.RoundId
import turnier.domain.RoundRepository
import turnier.domain.SwissPairing
import turnier.domain.TeamRepository
import turnier.domain.TournamentEvent
import turnier.domain.TournamentEventType
import turnier.domain.TournamentEvents
import turnier.domain.TournamentId
import turnier.domain.TournamentRepository
import turnier.domain.TournamentStatus
import turnier.vocabulary.InsufficientTeamsException
import turnier.vocabulary.TournamentNotStartableException
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import kotlin.random.Random

/**
 * A use case is a plain class implementing an inbound-port interface. It is wired
 * as a bean in [UseCaseConfiguration] — never annotated with @Service.
 *
 * The whole start flow is one transaction: the status transition and the round
 * creation commit together or not at all — a failed start leaves no partial round.
 */
@Transactional
class StartTournamentCommand(
    private val tournamentRepository: TournamentRepository,
    private val tournamentAccess: TournamentAccess,
    private val teamRepository: TeamRepository,
    private val roundRepository: RoundRepository,
    private val idGenerator: IdGenerator,
    private val random: Random,
    private val clock: Clock,
    private val tournamentEvents: TournamentEvents,
) : StartTournament {

    override fun start(tournamentId: TournamentId, owner: AdminUserId): StartedTournament {
        val tournament = tournamentAccess.organizedOrThrow(tournamentId, owner)
        if (tournament.status != TournamentStatus.SETUP) {
            throw TournamentNotStartableException(
                "Tournament ${tournamentId.value} cannot be started: it is ${tournament.status}, not SETUP.",
            )
        }
        val teams = teamRepository.findAllByTournament(tournamentId)
        if (teams.size < 2) {
            throw InsufficientTeamsException(
                "Tournament ${tournamentId.value} needs at least 2 teams to start, has ${teams.size}.",
            )
        }

        // An odd count seats the last three shuffled teams at a trio table.
        val pairing = SwissPairing.pairFirstRound(teams.map { it.id }, random)
        val round = Round(
            id = RoundId(idGenerator.newId()),
            tournamentId = tournamentId,
            number = 1,
            pairing = pairing,
        )
        roundRepository.save(round)

        val started = tournament.copy(status = TournamentStatus.ACTIVE, updatedAt = clock.instant())
        tournamentRepository.save(started)
        tournamentEvents.publish(TournamentEvent(TournamentEventType.TOURNAMENT_STARTED, tournamentId, round.id))
        return StartedTournament(started, round)
    }
}
