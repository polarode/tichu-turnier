package turnier.application.api

import turnier.domain.AdminUserId
import turnier.domain.Tournament
import turnier.domain.TournamentId

/** Inbound port (driving side). Controllers depend on this, never on the implementation. */
interface SetTotalRounds {
    /**
     * Changes the Total Rounds of the active tournament owned by [owner] — the one
     * setting not locked by the start (in setup they are part of the tournament form).
     *
     * Fails as not-found when [id] does not exist or is owned by another admin, as
     * [turnier.vocabulary.TournamentNotEditableException] unless the tournament is
     * active, as [turnier.vocabulary.InvalidFieldException] outside 1–20, and as
     * [turnier.vocabulary.TotalRoundsBelowRoundCountException] below the rounds
     * already drawn.
     */
    fun set(id: TournamentId, totalRounds: Int, owner: AdminUserId): Tournament
}
