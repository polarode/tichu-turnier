package turnier.application.usecase

import turnier.application.api.GetStatistics
import turnier.application.api.TeamStatisticsEntry
import turnier.application.api.TournamentStatistics
import turnier.domain.AdminUserId
import turnier.domain.Highlight
import turnier.domain.PlayedRound
import turnier.domain.Team
import turnier.domain.TeamRepository
import turnier.domain.TeamStatistics
import turnier.domain.TeamTrend
import turnier.domain.Tournament
import turnier.domain.TournamentId
import turnier.domain.TournamentRepository
import turnier.domain.TournamentStatus
import turnier.vocabulary.TournamentNotStartedException

/**
 * The admin's statistics read: loads every round with its games and confirmations and
 * builds the statistics from them with [buildTournamentStatistics]. Owner-scoped; a
 * tournament still in setup has no statistics yet (409).
 */
class GetStatisticsQuery(
    private val tournamentAccess: TournamentAccess,
    private val teamRepository: TeamRepository,
    private val playedRounds: PlayedRoundsReader,
) : GetStatistics {
    override fun get(tournamentId: TournamentId, owner: AdminUserId): TournamentStatistics {
        val tournament = tournamentAccess.organizedOrThrow(tournamentId, owner)
        if (tournament.status == TournamentStatus.SETUP) {
            throw TournamentNotStartedException("Tournament ${tournamentId.value} has no statistics before it starts")
        }
        return buildTournamentStatistics(
            tournament,
            teamRepository.findAllByTournament(tournamentId),
            playedRounds.of(tournamentId),
        )
    }
}

/**
 * The statistics read model of [tournament]: the Team Statistics of [teams] (ordered by
 * name, each with its name), the Highlights and the Team Trends, all over the completed
 * tables of [rounds] and scored with the tournament's own settings. Shared by every
 * statistics read; each read decides only who may see it and when.
 */
fun buildTournamentStatistics(
    tournament: Tournament,
    teams: List<Team>,
    rounds: List<PlayedRound>,
): TournamentStatistics {
    val byName = teams.sortedBy { it.name }
    val statistics: List<TeamStatistics> = TeamStatistics.compute(byName, rounds, tournament.settings)
    val highlights: List<Highlight> = Highlight.of(statistics, byName)
    val trends: List<TeamTrend> = TeamTrend.compute(byName, rounds, tournament.settings)
    return TournamentStatistics(
        teams = byName.zip(statistics) { team, teamStatistics -> TeamStatisticsEntry(team.name, teamStatistics, team.withdrawal?.reason) },
        highlights = highlights,
        trends = trends,
    )
}
