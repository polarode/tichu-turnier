package turnier.application.usecase

import turnier.application.api.AuthenticatedAdmin
import turnier.application.api.ListAllTournaments
import turnier.application.api.OrganizedTournament
import turnier.application.api.OrganizerRole
import turnier.domain.AdminUserRepository
import turnier.domain.TournamentRepository

/**
 * The owner's console list: every tournament on the platform, newest first, each with its
 * lead organizer's email. Every row carries [OrganizerRole.LEAD], the role the owner holds
 * on every tournament (see [TournamentAccess.roleOf]).
 */
class ListAllTournamentsQuery(
    private val tournamentRepository: TournamentRepository,
    private val adminUserRepository: AdminUserRepository,
) : ListAllTournaments {
    override fun listAll(requester: AuthenticatedAdmin): List<OrganizedTournament> {
        requester.requireOwner()
        return tournamentRepository.findAll()
            .sortedByDescending { it.createdAt }
            .map { organizedTournamentOf(it, OrganizerRole.LEAD, adminUserRepository) }
    }
}
