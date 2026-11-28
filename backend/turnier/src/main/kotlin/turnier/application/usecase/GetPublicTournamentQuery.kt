package turnier.application.usecase

import turnier.application.api.GetPublicTournament
import turnier.application.api.PublicFinalRankingEntry
import turnier.application.api.PublicPlayer
import turnier.application.api.PublicRound
import turnier.application.api.PublicTable
import turnier.application.api.PublicTableTotal
import turnier.application.api.PublicTeam
import turnier.application.api.PublicTournamentDetail
import turnier.domain.Standings
import turnier.domain.TableTotals
import turnier.domain.TeamRepository
import turnier.domain.TournamentId
import turnier.domain.TournamentRepository
import turnier.domain.TournamentStatus
import turnier.vocabulary.NotFoundException

/**
 * Builds the public view of one tournament. A tournament that is not public, not in
 * a publicly listable status, or unknown fails with the same not-found, so a setup or
 * private tournament cannot be told apart from a missing one. Teams are read once and
 * looked up by id, so each table lists its teams in seat order without a per-team query.
 *
 * The rounds come from [PlayedRoundsReader] because a Published tournament also shows
 * results. Table Totals and the Final Ranking are computed only for a PUBLISHED tournament;
 * in every other status they stay null and the games are never turned into anything public.
 * A team's totals are null at a table that is not completed yet.
 */
class GetPublicTournamentQuery(
    private val tournamentRepository: TournamentRepository,
    private val teamRepository: TeamRepository,
    private val playedRounds: PlayedRoundsReader,
) : GetPublicTournament {

    override fun get(id: TournamentId): PublicTournamentDetail {
        val tournament = tournamentRepository.findById(id)
        if (tournament == null || !tournament.isVisibleToSpectators()) {
            throw NotFoundException("Tournament ${id.value} not found")
        }

        val published = tournament.status == TournamentStatus.PUBLISHED
        val teams = teamRepository.findAllByTournament(id)
        val teamsById = teams.associateBy { it.id }
        val rounds = playedRounds.of(id).sortedBy { it.round.number }

        val publicRounds = rounds.map { played ->
            val totals = if (published) TableTotals.of(played, tournament.settings) else emptyMap()
            PublicRound(
                number = played.round.number,
                tables = played.round.pairing.tables.map { table ->
                    val tableTotals = totals[table.id].orEmpty()
                    PublicTable(
                        tableNumber = table.id.value,
                        trio = table.isTrio,
                        teams = table.seatedTeams.map { teamId ->
                            val team = teamsById.getValue(teamId)
                            PublicTeam(
                                id = team.id,
                                name = team.name,
                                players = team.players.map { PublicPlayer(id = it.id, name = it.name) },
                                totals = tableTotals[teamId]?.let {
                                    PublicTableTotal(victoryPoints = it.victoryPoints, tichuPoints = it.tichuPoints)
                                },
                                withdrawalReason = team.withdrawal?.reason,
                            )
                        },
                    )
                },
            )
        }

        val finalRanking = if (published) {
            Standings.compute(teams, rounds, tournament.settings).entries.map { entry ->
                PublicFinalRankingEntry(
                    rank = entry.rank,
                    teamId = entry.team.teamId,
                    teamName = entry.team.teamName,
                    gamesPlayed = entry.team.gamesPlayed,
                    victoryPoints = entry.team.victoryPoints,
                    tichuPoints = entry.team.tichuPoints,
                    withdrawalReason = entry.team.withdrawalReason,
                )
            }
        } else {
            null
        }

        return PublicTournamentDetail(
            id = tournament.id,
            name = tournament.name,
            status = tournament.status,
            rounds = publicRounds,
            finalRanking = finalRanking,
        )
    }
}
