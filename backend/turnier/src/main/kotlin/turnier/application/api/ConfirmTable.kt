package turnier.application.api

import turnier.domain.Table
import turnier.domain.TableConfirmations
import turnier.domain.TableKey
import turnier.domain.TableStatus
import turnier.domain.TeamId

/**
 * Inbound port (driving side) for the per-table confirmation workflow (S6a, #105;
 * ADR 0006). The principal is the team, so the session — not the request —
 * decides who confirms or retracts; only a team seated at the table may.
 * Requests that would change nothing (confirm when already confirmed, retract
 * when not confirmed) succeed with the current state.
 */
interface ConfirmTable {

    /**
     * Confirms every game at the table for the principal's team. [seenGames] are
     * the games the team confirms, as it last read them; they must match the
     * stored games exactly, so a confirmation never covers a game the team
     * didn't see.
     */
    fun confirm(key: TableKey, seenGames: List<SeenGame>, principal: AuthenticatedTeam): TableConfirmationState

    /** Withdraws the principal team's confirmation; rejected once the table is completed. */
    fun retract(key: TableKey, principal: AuthenticatedTeam): TableConfirmationState
}

/** One game as the confirming team last read it. */
data class SeenGame(val gameNumber: Int, val version: Int)

/** A table's confirmation state: the derived [status] and the confirmed teams in seat order. */
data class TableConfirmationState(
    val status: TableStatus,
    val confirmedTeamIds: List<TeamId>,
) {
    companion object {
        /** The state of [table] given who confirmed it; none by default, as on a fresh table. A withdrawn team needs no confirmation (ADR 0011). */
        fun of(
            table: Table,
            confirmed: Set<TeamId> = emptySet(),
            withdrawnTeamIds: Set<TeamId> = emptySet(),
        ): TableConfirmationState =
            TableConfirmations(table, confirmed, withdrawnTeamIds).let { TableConfirmationState(it.status, it.confirmedInSeatOrder) }
    }
}
