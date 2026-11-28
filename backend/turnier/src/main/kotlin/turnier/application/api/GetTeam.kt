package turnier.application.api

import turnier.domain.AdminUserId
import turnier.domain.Team
import turnier.domain.TeamId
import turnier.domain.TournamentId

interface GetTeam {
    /**
     * Fails as not-found when the tournament or the team does not exist, or when
     * either belongs to another admin.
     */
    fun get(tournamentId: TournamentId, teamId: TeamId, owner: AdminUserId): Team
}
