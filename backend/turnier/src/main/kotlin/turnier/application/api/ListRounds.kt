package turnier.application.api

import turnier.domain.AdminUserId
import turnier.domain.ForfeitGame
import turnier.domain.Round
import turnier.domain.Table
import turnier.domain.TeamId
import turnier.domain.TournamentId

interface ListRounds {
    /** Fails as not-found when the tournament does not exist or is owned by another admin. */
    fun list(tournamentId: TournamentId, owner: AdminUserId): List<RoundOverview>
}

/**
 * A round as the admin follows it (S5d, #102): the pairing plus, per table,
 * the games entered so far — read-only, scored server-side (ADR 0004).
 */
data class RoundOverview(
    val round: Round,
    val tables: List<TableOverview>,
)

/**
 * One table of a [RoundOverview]: the seating, its entered games (by game number), its confirmation
 * state, its Forfeit Games ([forfeits], all of them, ADR 0011) and the seated teams that withdrew
 * ([withdrawnTeamIds], in seat order).
 */
data class TableOverview(
    val table: Table,
    val games: List<RecordedGame>,
    val confirmation: TableConfirmationState,
    val forfeits: List<ForfeitGame>,
    val withdrawnTeamIds: List<TeamId>,
)
