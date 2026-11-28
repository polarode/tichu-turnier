package turnier.application.usecase

import turnier.application.api.CorrectGame
import turnier.application.api.GameWriteRequest
import turnier.application.api.RecordedGame
import turnier.domain.AdminUserId
import turnier.domain.GameCorrection
import turnier.domain.GameRepository
import turnier.domain.RoundRepository
import turnier.domain.Table
import turnier.domain.TableConfirmationRepository
import turnier.domain.TableConfirmations
import turnier.domain.TableKey
import turnier.domain.TeamId
import turnier.domain.TeamRepository
import turnier.domain.TournamentEvent
import turnier.domain.TournamentEventType
import turnier.domain.TournamentEvents
import turnier.domain.TournamentId
import turnier.domain.TournamentRepository
import turnier.domain.TournamentStatus
import turnier.vocabulary.TableNotCompletedException
import turnier.vocabulary.TournamentNotActiveException
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * The organizer's game correction (last-resort fix, ADR 0010). A plain
 * class wired as a bean in [UseCaseConfiguration].
 *
 * One transaction. The tournament is row-locked first, so a correction and a
 * concurrent finish run one at a time, then the organizer check runs
 * ([TournamentAccess]: the lead or a co-organizer, otherwise not-found).
 *
 * The raw facts are validated exactly as a team edit validates them
 * ([GameWriteRules]), the outcome is re-derived from them, and the version is
 * checked by the conditional update: the first commit wins. The correction stamps
 * the organizer and the instant from the injected [Clock]. Standings are computed
 * on read, so the correction reaches them without further writes.
 */
@Transactional
class CorrectGameCommand(
    private val tournamentRepository: TournamentRepository,
    private val tournamentAccess: TournamentAccess,
    private val roundRepository: RoundRepository,
    private val teamRepository: TeamRepository,
    private val gameRepository: GameRepository,
    private val confirmationRepository: TableConfirmationRepository,
    private val clock: Clock,
    private val tournamentEvents: TournamentEvents,
) : CorrectGame {

    override fun correct(
        tournamentId: TournamentId,
        roundNumber: Int,
        tableNumber: Int,
        request: GameWriteRequest,
        admin: AdminUserId,
    ): RecordedGame {
        // Lock before reading, so a request that waited sees the state the first one committed.
        tournamentRepository.lock(tournamentId)
        val tournament = tournamentAccess.organizedOrThrow(tournamentId, admin)
        if (tournament.status != TournamentStatus.ACTIVE && tournament.status != TournamentStatus.COMPLETED) {
            throw TournamentNotActiveException(
                "Tournament ${tournamentId.value} is ${tournament.status}; games are only corrected while it is active or completed",
            )
        }

        requireVersionOnUpdate(create = false, request)
        val (round, table) = findTable(roundRepository, tournamentId, roundNumber, tableNumber)
        requireGameNumber(request.gameNumber, table)
        val withdrawn = withdrawalsOf(teamRepository, tournamentId).keys
        requireCompleted(TableKey(tournamentId, roundNumber, tableNumber), table, withdrawn)

        val baseGame = validatedGame(teamRepository, tournament, round, table, request)
        val corrected = updateGame(gameRepository, baseGame.key, request.version!!) {
            baseGame.copy(
                id = it.id,
                version = it.version,
                correction = GameCorrection(admin, clock.instant()),
            )
        }

        tournamentEvents.publish(TournamentEvent(TournamentEventType.GAME_RECORDED, tournamentId, round.id, table.id))

        return RecordedGame.of(corrected, tournament.settings)
    }

    /**
     * Takes the table lock (shared with the team writes and confirmations) and
     * requires the table COMPLETED: its games are final only then (ADR 0006). Under
     * the lock, no confirmation or retract can change the status mid-correction.
     */
    private fun requireCompleted(key: TableKey, table: Table, withdrawn: Set<TeamId>) {
        roundRepository.lockTable(key)
        if (!TableConfirmations(table, confirmationRepository.findByTable(key), withdrawn).isCompleted) {
            throw TableNotCompletedException(
                "Table ${table.id.value} is not completed; only a completed table's games can be corrected",
            )
        }
    }
}
