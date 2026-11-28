package turnier.application.usecase

import turnier.domain.GameRepository
import turnier.domain.PlayedRound
import turnier.domain.RoundRepository
import turnier.domain.TableConfirmationRepository
import turnier.domain.TeamRepository
import turnier.domain.TournamentId

/**
 * Reads every round of a tournament with its entered games and confirmations: the
 * input of the Standings, shared by the standings read and the next round's
 * pairing. A plain class wired as a bean in [UseCaseConfiguration].
 */
class PlayedRoundsReader(
    private val roundRepository: RoundRepository,
    private val gameRepository: GameRepository,
    private val confirmationRepository: TableConfirmationRepository,
    private val teamRepository: TeamRepository,
) {
    /**
     * The tournament's rounds in round order, each with its games, confirmed teams per table
     * and the tournament's withdrawals (ADR 0011), so Forfeit Games reach the standings.
     */
    fun of(tournamentId: TournamentId): List<PlayedRound> {
        val withdrawals = withdrawalsOf(teamRepository, tournamentId)
        return roundRepository.findByTournament(tournamentId).map { round ->
            PlayedRound(
                round = round,
                games = gameRepository.findByRound(tournamentId, round.number),
                confirmations = confirmationRepository.findByRound(tournamentId, round.number),
                withdrawals = withdrawals,
            )
        }
    }
}
