package turnier.testsupport

import turnier.domain.AdminUserId
import turnier.domain.CoOrganizer
import turnier.domain.CoOrganizerRepository
import turnier.domain.TournamentId

/** In-memory double for [CoOrganizerRepository], used by pure use-case tests. */
class InMemoryCoOrganizerRepository : CoOrganizerRepository {

    private val rows = LinkedHashMap<Pair<TournamentId, AdminUserId>, CoOrganizer>()

    override fun add(coOrganizer: CoOrganizer) {
        rows[coOrganizer.tournamentId to coOrganizer.adminUserId] = coOrganizer
    }

    override fun remove(tournamentId: TournamentId, adminUserId: AdminUserId) {
        rows.remove(tournamentId to adminUserId)
    }

    override fun isCoOrganizer(tournamentId: TournamentId, adminUserId: AdminUserId): Boolean =
        rows.containsKey(tournamentId to adminUserId)

    override fun findByTournament(tournamentId: TournamentId): List<CoOrganizer> =
        rows.values.filter { it.tournamentId == tournamentId }.sortedBy { it.addedAt }

    override fun findTournamentIdsByAdmin(adminUserId: AdminUserId): List<TournamentId> =
        rows.values.filter { it.adminUserId == adminUserId }.map { it.tournamentId }
}
