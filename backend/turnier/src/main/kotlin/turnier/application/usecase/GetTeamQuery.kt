package turnier.application.usecase

import turnier.application.api.GetTeam
import turnier.domain.AdminUserId
import turnier.domain.Team
import turnier.domain.TeamId
import turnier.domain.TeamRepository
import turnier.domain.TournamentId
import turnier.domain.TournamentRepository
import turnier.vocabulary.NotFoundException

/**
 * Fetches one team of the caller's tournament. Both scoping dimensions are checked:
 * the tournament must be owned by [owner], and the team must belong to that
 * tournament — a valid team id from a foreign tournament fails as not-found, never
 * as forbidden, so the caller cannot learn that the id exists.
 */
class GetTeamQuery(
    private val tournamentAccess: TournamentAccess,
    private val teamRepository: TeamRepository,
) : GetTeam {

    override fun get(tournamentId: TournamentId, teamId: TeamId, owner: AdminUserId): Team {
        tournamentAccess.organizedOrThrow(tournamentId, owner)
        return teamRepository.findById(teamId, tournamentId)
            ?: throw NotFoundException("Team ${teamId.value} not found in tournament ${tournamentId.value}")
    }
}
