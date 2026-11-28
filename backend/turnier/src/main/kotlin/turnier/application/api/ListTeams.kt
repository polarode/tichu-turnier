package turnier.application.api

import turnier.domain.AdminUserId
import turnier.domain.TournamentId
import turnier.domain.Team

interface ListTeams {
    /** Fails as not-found when the tournament does not exist or is owned by another admin. */
    fun list(tournamentId: TournamentId, owner: AdminUserId): List<Team>
}
