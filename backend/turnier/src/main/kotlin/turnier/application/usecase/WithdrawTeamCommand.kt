package turnier.application.usecase

import turnier.application.api.WithdrawTeam
import turnier.domain.AdminUserId
import turnier.domain.ForfeitCompensation
import turnier.domain.RoundRepository
import turnier.domain.TeamId
import turnier.domain.TeamRepository
import turnier.domain.TournamentEvent
import turnier.domain.TournamentEventType
import turnier.domain.TournamentEvents
import turnier.domain.TournamentId
import turnier.domain.TournamentRepository
import turnier.domain.TournamentStatus
import turnier.domain.Withdrawal
import turnier.domain.WithdrawalReason
import turnier.vocabulary.NotFoundException
import turnier.vocabulary.TeamAlreadyWithdrawnException
import turnier.vocabulary.TournamentNotStartedException
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * The organizer's Withdrawal of a team (ADR 0011). A plain class wired as a bean in
 * [UseCaseConfiguration].
 *
 * One transaction. The tournament is row-locked first, then the organizer check runs
 * ([TournamentAccess]: the lead or a co-organizer, otherwise not-found). A withdrawal is
 * possible in any status after setup, even once published. It is stamped with the highest
 * drawn round, the instant from the injected [Clock] and the organizer. Standings are
 * computed on read, so the withdrawal reaches them without further writes.
 */
@Transactional
class WithdrawTeamCommand(
    private val tournamentRepository: TournamentRepository,
    private val tournamentAccess: TournamentAccess,
    private val roundRepository: RoundRepository,
    private val teamRepository: TeamRepository,
    private val clock: Clock,
    private val tournamentEvents: TournamentEvents,
) : WithdrawTeam {

    override fun withdraw(
        tournamentId: TournamentId,
        teamId: TeamId,
        reason: WithdrawalReason,
        compensation: ForfeitCompensation,
        admin: AdminUserId,
    ): Withdrawal {
        // Lock before reading, so a request that waited sees the state the first one committed.
        tournamentRepository.lock(tournamentId)
        val tournament = tournamentAccess.organizedOrThrow(tournamentId, admin)
        if (tournament.status == TournamentStatus.SETUP) {
            throw TournamentNotStartedException(
                "Tournament ${tournamentId.value} has not started; teams can only withdraw once it has",
            )
        }
        val team = teamRepository.findById(teamId, tournamentId)
            ?: throw NotFoundException("Team ${teamId.value} not found in tournament ${tournamentId.value}")
        if (team.isWithdrawn) {
            throw TeamAlreadyWithdrawnException("Team ${teamId.value} has already withdrawn")
        }
        val roundNumber = roundRepository.findByTournament(tournamentId).maxOfOrNull { it.number }
            ?: throw TournamentNotStartedException("Tournament ${tournamentId.value} has no drawn round yet")

        val withdrawal = Withdrawal(reason, compensation, roundNumber, clock.instant(), admin)
        teamRepository.updateWithdrawal(teamId, tournamentId, withdrawal)

        tournamentEvents.publish(TournamentEvent(TournamentEventType.TEAM_WITHDRAWAL_CHANGED, tournamentId))

        return withdrawal
    }
}
