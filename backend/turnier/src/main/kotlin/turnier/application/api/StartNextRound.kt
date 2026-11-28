package turnier.application.api

import turnier.domain.AdminUserId
import turnier.domain.Round
import turnier.domain.TournamentId

/** Inbound port (driving side). Controllers depend on this, never on the implementation. */
interface StartNextRound {
    /**
     * Draws and saves the next round of the active tournament owned by [owner], paired
     * from the current Standings. Fails typed (no side effects) as not-found for a
     * foreign or unknown tournament, as [turnier.vocabulary.TournamentNotActiveException]
     * unless active, as [turnier.vocabulary.RoundIncompleteException] while a table of
     * the current round is not completed, and as
     * [turnier.vocabulary.TotalRoundsReachedException] once the Total Rounds are reached.
     */
    fun start(tournamentId: TournamentId, owner: AdminUserId): Round
}
