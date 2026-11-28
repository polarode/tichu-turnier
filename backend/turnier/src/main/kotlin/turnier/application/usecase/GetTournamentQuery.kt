package turnier.application.usecase

import turnier.application.api.GetTournament
import turnier.application.api.OrganizedTournament
import turnier.application.api.OrganizerRole
import turnier.domain.AdminUserId
import turnier.domain.AdminUserRepository
import turnier.domain.Tournament
import turnier.domain.TournamentId

class GetTournamentQuery(
    private val tournamentAccess: TournamentAccess,
    private val adminUserRepository: AdminUserRepository,
) : GetTournament {
    override fun get(id: TournamentId, caller: AdminUserId): OrganizedTournament {
        val organized = tournamentAccess.organizedWithRoleOrThrow(id, caller)
        return organizedTournamentOf(organized.tournament, organized.role, adminUserRepository)
    }
}

/**
 * [tournament] as seen by an organizer with [role]: the lead organizer's email comes along
 * with it. Shared by the single read and the dashboard list so both return the same shape.
 */
internal fun organizedTournamentOf(
    tournament: Tournament,
    role: OrganizerRole,
    adminUserRepository: AdminUserRepository,
): OrganizedTournament = OrganizedTournament(
    tournament = tournament,
    role = role,
    leadOrganizerEmail = adminUserRepository.requireById(tournament.ownerId).email,
)
