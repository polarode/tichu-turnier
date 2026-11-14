package turnier.application.usecase

import turnier.application.api.CreateTournament
import turnier.application.api.TournamentWriteRequest
import turnier.domain.AdminUserId
import turnier.domain.IdGenerator
import turnier.domain.Tournament
import turnier.domain.TournamentId
import turnier.domain.TournamentRepository
import turnier.domain.TournamentSettings
import turnier.domain.TournamentStatus
import java.time.Clock

/**
 * A use case is a plain class implementing an inbound-port interface. It is wired
 * as a bean in [UseCaseConfiguration] — never annotated with @Service.
 */
class CreateTournamentCommand(
    private val repository: TournamentRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) : CreateTournament {

    override fun create(command: TournamentWriteRequest, owner: AdminUserId): Tournament {
        val name = command.name.trim()
        TournamentInputValidator.validate(name, command.maxTeams, command.settings)

        val now = clock.instant()
        val tournament = Tournament(
            id = TournamentId(idGenerator.newId()),
            ownerId = owner,
            name = name,
            description = command.description.trim(),
            maxTeams = command.maxTeams,
            settings = TournamentSettings(
                grandTichuBonus = command.settings.grandTichuBonus,
                doubleWinBonus = command.settings.doubleWinBonus,
                totalRounds = command.settings.totalRounds,
            ),
            // Every new tournament enters the status machine at its first state.
            status = TournamentStatus.SETUP,
            createdAt = now,
            updatedAt = now,
        )
        return repository.save(tournament)
    }
}
