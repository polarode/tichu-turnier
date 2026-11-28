package turnier.application.usecase

import turnier.application.api.CoOrganizerEntry
import turnier.application.api.LeadOrganizer
import turnier.application.api.ListOrganizers
import turnier.application.api.Organizers
import turnier.domain.AdminStatus
import turnier.domain.AdminUserId
import turnier.domain.AdminUserRepository
import turnier.domain.CoOrganizerRepository
import turnier.domain.Tournament
import turnier.domain.TournamentId

/**
 * Any organizer of a tournament may list its organizers. A plain class wired as a bean in
 * [UseCaseConfiguration].
 */
class ListOrganizersQuery(
    private val tournamentAccess: TournamentAccess,
    private val coOrganizerRepository: CoOrganizerRepository,
    private val adminUserRepository: AdminUserRepository,
) : ListOrganizers {

    override fun list(tournamentId: TournamentId, caller: AdminUserId): Organizers =
        organizersOf(tournamentAccess.organizedOrThrow(tournamentId, caller), coOrganizerRepository, adminUserRepository)
}

/**
 * The organizer list of [tournament]: its lead (the `ownerId`) and the co-organizers, oldest
 * first. Shared by the list and the add use cases so both return the same shape.
 */
internal fun organizersOf(
    tournament: Tournament,
    coOrganizerRepository: CoOrganizerRepository,
    adminUserRepository: AdminUserRepository,
): Organizers {
    val lead = adminUserRepository.requireById(tournament.ownerId)
    return Organizers(
        lead = LeadOrganizer(adminUserId = lead.id, email = lead.email, disabled = lead.status == AdminStatus.DISABLED),
        coOrganizers = coOrganizerRepository.findByTournament(tournament.id).map { row ->
            val admin = adminUserRepository.requireById(row.adminUserId)
            CoOrganizerEntry(
                adminUserId = admin.id,
                email = admin.email,
                addedAt = row.addedAt,
                disabled = admin.status == AdminStatus.DISABLED,
            )
        },
    )
}
