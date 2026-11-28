package turnier.application.api

import turnier.domain.AdminUserId
import turnier.domain.TeamId
import turnier.domain.TournamentId

/** Inbound port (driving side). Controllers depend on this, never on the implementation. */
interface DeleteTeam {
    /**
     * Removes the team and its players from the tournament owned by [owner]. Fails as
     * not-found when the tournament or the team does not exist, or when either belongs
     * to another admin. Fails as [turnier.vocabulary.TournamentNotEditableException]
     * (`409 TOURNAMENT_NOT_EDITABLE`) once the tournament has left the setup state.
     */
    fun delete(tournamentId: TournamentId, teamId: TeamId, owner: AdminUserId)
}
