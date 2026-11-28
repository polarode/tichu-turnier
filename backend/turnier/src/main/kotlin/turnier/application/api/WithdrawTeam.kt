package turnier.application.api

import turnier.domain.AdminUserId
import turnier.domain.ForfeitCompensation
import turnier.domain.TeamId
import turnier.domain.TournamentId
import turnier.domain.Withdrawal
import turnier.domain.WithdrawalReason

/**
 * Inbound port (driving side) for the organizer's Withdrawal of a team (ADR 0011). The
 * principal is the organizer; the lead or a co-organizer may withdraw, anyone else gets
 * not-found.
 */
interface WithdrawTeam {

    /**
     * Records the team's withdrawal with [reason] and [compensation], stamped with the
     * highest drawn round, the instant and [admin]. Fails typed with no side effects:
     * not-found for a foreign or unknown tournament or team,
     * [turnier.vocabulary.TournamentNotStartedException] in setup, and
     * [turnier.vocabulary.TeamAlreadyWithdrawnException] for a team already withdrawn.
     */
    fun withdraw(
        tournamentId: TournamentId,
        teamId: TeamId,
        reason: WithdrawalReason,
        compensation: ForfeitCompensation,
        admin: AdminUserId,
    ): Withdrawal
}
