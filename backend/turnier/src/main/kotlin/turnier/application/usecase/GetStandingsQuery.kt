package turnier.application.usecase

import turnier.application.api.GetStandings
import turnier.domain.AdminUserId
import turnier.domain.Standings
import turnier.domain.TeamRepository
import turnier.domain.TournamentId
import turnier.domain.TournamentRepository
import turnier.domain.TournamentStatus
import turnier.vocabulary.TournamentNotStartedException

/**
 * The admin's standings read: loads every round with its games and confirmations
 * and hands them to [Standings.compute], the one standings implementation the
 * next round's pairing uses as well. Owner-scoped; a tournament still in setup has
 * no standings yet (409).
 */
class GetStandingsQuery(
    private val tournamentAccess: TournamentAccess,
    private val teamRepository: TeamRepository,
    private val playedRounds: PlayedRoundsReader,
) : GetStandings {
    override fun get(tournamentId: TournamentId, owner: AdminUserId): Standings {
        val tournament = tournamentAccess.organizedOrThrow(tournamentId, owner)
        if (tournament.status == TournamentStatus.SETUP) {
            throw TournamentNotStartedException("Tournament ${tournamentId.value} has no standings before it starts")
        }
        val rounds = playedRounds.of(tournamentId)
        return Standings.compute(teamRepository.findAllByTournament(tournamentId), rounds, tournament.settings)
    }
}
