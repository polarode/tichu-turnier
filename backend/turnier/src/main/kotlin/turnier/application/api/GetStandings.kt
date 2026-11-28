package turnier.application.api

import turnier.domain.AdminUserId
import turnier.domain.Standings
import turnier.domain.TournamentId

/** Inbound port (driving side). Controllers depend on this, never on the implementation. */
interface GetStandings {
    /**
     * The current Standings of the tournament owned by [owner] — admin-only: teams
     * and the public never see standings before the results are published.
     * Fails as not-found when the tournament does not exist or is owned by another admin,
     * and as [turnier.vocabulary.TournamentNotStartedException] while it is still in setup.
     */
    fun get(tournamentId: TournamentId, owner: AdminUserId): Standings
}
