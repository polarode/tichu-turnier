package turnier.application.usecase

import turnier.application.api.AuthenticatedTeam
import turnier.application.api.GameWriteRequest
import turnier.application.api.RecordGame
import turnier.application.api.RecordedGame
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
import turnier.vocabulary.GameConfirmedException
import turnier.vocabulary.GameNotFoundException
import turnier.vocabulary.TeamWithdrawnException
import turnier.vocabulary.TournamentNotActiveException
import org.springframework.transaction.annotation.Transactional

/**
 * A use case is a plain class implementing an inbound-port interface. It is wired
 * as a bean in [UseCaseConfiguration] — never annotated with @Service.
 *
 * Authorization: any team seated at the table (its id appears in the table's
 * pairing teams) may create or edit any game at that table — a team session is
 * shared by both team members, so there is no per-team ownership of a game. The
 * seat check happens here, from the session's own team id; the request can never
 * widen it.
 *
 * The whole submit is one transaction (@Transactional): either the game row and
 * its four participants commit together or nothing is written. It takes the
 * round table's lock first and is rejected once the table is frozen (ADR 0006).
 * Games are only written while the tournament is ACTIVE; the status check runs
 * before the freeze check, so a finished tournament answers TOURNAMENT_NOT_ACTIVE.
 * A withdrawn team records nothing, and no one creates or edits a game whose matchup
 * includes a team withdrawn in this round: its played games stand but are frozen, and
 * its owed games are Forfeit Games (ADR 0011). Both answer TEAM_WITHDRAWN.
 * Versioning is optimistic: create assigns version 1, update carries the version
 * and the first commit wins.
 */
@Transactional
class RecordGameCommand(
    private val tournamentRepository: TournamentRepository,
    private val roundRepository: RoundRepository,
    private val teamRepository: TeamRepository,
    private val gameRepository: GameRepository,
    private val confirmationRepository: TableConfirmationRepository,
    private val tournamentEvents: TournamentEvents,
) : RecordGame {

    override fun create(
        tournamentId: TournamentId,
        roundNumber: Int,
        tableNumber: Int,
        request: GameWriteRequest,
        principal: AuthenticatedTeam,
    ): RecordedGame = record(tournamentId, roundNumber, tableNumber, request, principal, create = true)

    override fun update(
        tournamentId: TournamentId,
        roundNumber: Int,
        tableNumber: Int,
        request: GameWriteRequest,
        principal: AuthenticatedTeam,
    ): RecordedGame = record(tournamentId, roundNumber, tableNumber, request, principal, create = false)

    private fun record(
        tournamentId: TournamentId,
        roundNumber: Int,
        tableNumber: Int,
        request: GameWriteRequest,
        principal: AuthenticatedTeam,
        create: Boolean,
    ): RecordedGame {
        requireVersionOnUpdate(create, request)

        val (round, table) = findTable(roundRepository, tournamentId, roundNumber, tableNumber)
        table.requireSeated(principal.teamId)
        requireGameNumber(request.gameNumber, table)

        val tournament = tournamentRepository.findById(tournamentId)
            ?: throw GameNotFoundException("Tournament ${tournamentId.value} not found")
        if (tournament.status != TournamentStatus.ACTIVE) {
            throw TournamentNotActiveException(
                "Tournament ${tournamentId.value} is ${tournament.status}; games are only recorded while it is active",
            )
        }
        val withdrawals = withdrawalsOf(teamRepository, tournamentId)
        if (principal.teamId in withdrawals) {
            throw TeamWithdrawnException("Team ${principal.teamId.value} withdrew; it can no longer record games")
        }
        val withdrawnHere = withdrawals.filterValues { it.roundNumber == round.number }.keys
        if (table.playingTeams(request.gameNumber).any { it in withdrawnHere }) {
            throw TeamWithdrawnException(
                "Game ${request.gameNumber} at table ${table.id.value} includes a withdrawn team and is frozen",
            )
        }
        requireNotFrozen(TableKey(tournamentId, round.number, table.id.value), table, withdrawals.keys)

        val baseGame = validatedGame(teamRepository, tournament, round, table, request)

        val recorded = if (create) {
            gameRepository.create(baseGame)
        } else {
            updateGame(gameRepository, baseGame.key, request.version!!) {
                // Keep an organizer's correction stamp; only the facts change.
                baseGame.copy(id = it.id, version = it.version, correction = it.correction)
            }
        }

        tournamentEvents.publish(TournamentEvent(TournamentEventType.GAME_RECORDED, tournamentId, round.id, table.id))

        return RecordedGame.of(recorded, tournament.settings)
    }

    /**
     * Takes the table lock (shared with [ConfirmTableCommand]) and rejects the
     * write once any team confirmed: games freeze at the first confirmation
     * (ADR 0006). Under the lock, no confirmation can commit before this write.
     */
    private fun requireNotFrozen(key: TableKey, table: Table, withdrawn: Set<TeamId>) {
        roundRepository.lockTable(key)
        val confirmations = TableConfirmations(table, confirmationRepository.findByTable(key), withdrawn)
        if (confirmations.isFrozen) {
            throw GameConfirmedException(
                "Table ${table.id.value} is ${confirmations.status.name.lowercase()}; its games are frozen",
            )
        }
    }
}
