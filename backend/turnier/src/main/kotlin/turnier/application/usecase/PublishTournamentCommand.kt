package turnier.application.usecase

import turnier.application.api.PublishTournament
import turnier.domain.AdminUserId
import turnier.domain.Tournament
import turnier.domain.TournamentEvent
import turnier.domain.TournamentEventType
import turnier.domain.TournamentEvents
import turnier.domain.TournamentId
import turnier.domain.TournamentRepository
import turnier.domain.TournamentStatus
import turnier.vocabulary.TournamentNotCompletedException
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Publishes the results of a completed tournament (S7c, #116). A plain class wired as a
 * bean in [UseCaseConfiguration] — never annotated with @Service.
 *
 * One transaction that first row-locks the tournament, so a concurrent publish runs
 * one at a time and the second one sees `published` and is rejected.
 */
@Transactional
class PublishTournamentCommand(
    private val tournamentRepository: TournamentRepository,
    private val tournamentAccess: TournamentAccess,
    private val clock: Clock,
    private val tournamentEvents: TournamentEvents,
) : PublishTournament {

    override fun publish(tournamentId: TournamentId, owner: AdminUserId): Tournament {
        // Lock before reading, so a request that waited sees the state the first one committed.
        tournamentRepository.lock(tournamentId)
        val tournament = tournamentAccess.organizedOrThrow(tournamentId, owner)
        if (tournament.status != TournamentStatus.COMPLETED) {
            throw TournamentNotCompletedException(
                "Tournament ${tournamentId.value} is ${tournament.status}; only a completed tournament publishes",
            )
        }

        val published = tournament.copy(status = TournamentStatus.PUBLISHED, updatedAt = clock.instant())
        val saved = tournamentRepository.save(published)
        tournamentEvents.publish(TournamentEvent(TournamentEventType.RESULTS_PUBLISHED, tournamentId))
        return saved
    }
}
