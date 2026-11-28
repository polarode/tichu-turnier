package turnier.application.usecase

import turnier.application.api.ListRounds
import turnier.application.api.RecordedGame
import turnier.application.api.RoundOverview
import turnier.application.api.TableConfirmationState
import turnier.application.api.TableOverview
import turnier.domain.AdminUserId
import turnier.domain.GameRepository
import turnier.domain.RoundRepository
import turnier.domain.TableConfirmationRepository
import turnier.domain.TeamRepository
import turnier.domain.TournamentId
import turnier.domain.TournamentRepository

/**
 * The admin's rounds read: every round with each table's entered games,
 * scored by [RecordedGame.of] — the same path the team reads and the write
 * responses take. Owner-scoped; there is no admin write path for games. A table's
 * Table Status counts withdrawn teams as not needing a confirmation (ADR 0011).
 */
class ListRoundsQuery(
    private val tournamentAccess: TournamentAccess,
    private val roundRepository: RoundRepository,
    private val gameRepository: GameRepository,
    private val confirmationRepository: TableConfirmationRepository,
    private val teamRepository: TeamRepository,
) : ListRounds {
    override fun list(tournamentId: TournamentId, owner: AdminUserId): List<RoundOverview> {
        val settings = tournamentAccess.organizedOrThrow(tournamentId, owner).settings
        val withdrawals = withdrawalsOf(teamRepository, tournamentId)
        return roundRepository.findByTournament(tournamentId).map { round ->
            val gamesByTable = gameRepository.findByRound(tournamentId, round.number).groupBy { it.tableNumber }
            val confirmedByTable = confirmationRepository.findByRound(tournamentId, round.number)
            RoundOverview(
                round = round,
                tables = round.pairing.tables.map { table ->
                    val games = gamesByTable[table.id.value].orEmpty()
                    TableOverview(
                        table = table,
                        games = games.map { RecordedGame.of(it, settings) },
                        confirmation = TableConfirmationState.of(
                            table,
                            confirmedByTable[table.id].orEmpty(),
                            withdrawals.keys,
                        ),
                        forfeits = tableForfeits(round, table, games, withdrawals),
                        withdrawnTeamIds = table.seatedTeams.filter { it in withdrawals },
                    )
                },
            )
        }
    }
}
