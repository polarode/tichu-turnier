package turnier.application.api

import turnier.domain.AdminUserId
import turnier.domain.Tournament
import turnier.domain.TournamentId

/** Inbound port (driving side). Controllers depend on this, never on the implementation. */
interface FinishTournament {
    /**
     * Finishes the active tournament owned by [owner], moving it to `completed`.
     * Fails typed (no side effects) as not-found for a foreign or unknown tournament,
     * as [turnier.vocabulary.TournamentNotActiveException] unless active, as
     * [turnier.vocabulary.RoundsRemainingException] while fewer rounds than the Total
     * Rounds are played, and as [turnier.vocabulary.RoundIncompleteException] while a
     * table of the last round is not completed.
     */
    fun finish(tournamentId: TournamentId, owner: AdminUserId): Tournament
}
