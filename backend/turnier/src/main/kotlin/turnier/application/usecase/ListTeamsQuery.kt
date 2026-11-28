package turnier.application.usecase

import turnier.application.api.ListTeams
import turnier.domain.AdminUserId
import turnier.domain.Team
import turnier.domain.TeamRepository
import turnier.domain.TournamentId
import turnier.domain.TournamentRepository

/** Lists the teams of the caller's tournament. Ownership-scoped: 404 on foreign ids. */
class ListTeamsQuery(
    private val tournamentAccess: TournamentAccess,
    private val teamRepository: TeamRepository,
) : ListTeams {

    override fun list(tournamentId: TournamentId, owner: AdminUserId): List<Team> {
        tournamentAccess.organizedOrThrow(tournamentId, owner)
        return teamRepository.findAllByTournament(tournamentId)
    }
}
