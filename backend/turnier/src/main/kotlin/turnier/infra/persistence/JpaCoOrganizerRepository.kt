package turnier.infra.persistence

import turnier.domain.AdminUserId
import turnier.domain.CoOrganizer
import turnier.domain.CoOrganizerRepository
import turnier.domain.TournamentId

/**
 * Driven adapter implementing [CoOrganizerRepository] on top of Spring Data JPA and
 * PostgreSQL (schema managed by Flyway). A plain class, wired as a bean by
 * [PersistenceConfiguration].
 */
class JpaCoOrganizerRepository(
    private val springData: SpringDataCoOrganizerRepository,
) : CoOrganizerRepository {

    override fun add(coOrganizer: CoOrganizer) {
        springData.save(
            CoOrganizerEntity(
                tournamentId = coOrganizer.tournamentId.value,
                adminUserId = coOrganizer.adminUserId.value,
                addedAt = coOrganizer.addedAt,
            ),
        )
    }

    override fun remove(tournamentId: TournamentId, adminUserId: AdminUserId) {
        springData.deleteByTournamentIdAndAdminUserId(tournamentId.value, adminUserId.value)
    }

    override fun isCoOrganizer(tournamentId: TournamentId, adminUserId: AdminUserId): Boolean =
        springData.existsByTournamentIdAndAdminUserId(tournamentId.value, adminUserId.value)

    override fun findByTournament(tournamentId: TournamentId): List<CoOrganizer> =
        springData.findAllByTournamentIdOrderByAddedAtAsc(tournamentId.value).map {
            CoOrganizer(
                tournamentId = TournamentId(it.tournamentId),
                adminUserId = AdminUserId(it.adminUserId),
                addedAt = it.addedAt,
            )
        }

    override fun findTournamentIdsByAdmin(adminUserId: AdminUserId): List<TournamentId> =
        springData.findAllByAdminUserId(adminUserId.value).map { TournamentId(it.tournamentId) }
}
