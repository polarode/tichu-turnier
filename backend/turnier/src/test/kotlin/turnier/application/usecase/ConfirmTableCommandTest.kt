package turnier.application.usecase

import turnier.application.api.AuthenticatedTeam
import turnier.application.api.ConfirmTable
import turnier.application.api.GameWriteRequest
import turnier.application.api.PlayerResultInput
import turnier.application.api.RecordGame
import turnier.application.api.SeenGame
import turnier.application.api.TeamResultInput
import turnier.domain.AdminUserId
import turnier.domain.ForfeitCompensation

import turnier.domain.Pairing
import turnier.domain.Player
import turnier.domain.PlayerId
import turnier.domain.Round
import turnier.domain.RoundId
import turnier.domain.Table
import turnier.domain.TableId
import turnier.domain.TableKey
import turnier.domain.TableStatus
import turnier.domain.TournamentEvent
import turnier.domain.TournamentEventType
import turnier.domain.Team
import turnier.domain.TeamId
import turnier.domain.TichuCall
import turnier.domain.Tournament
import turnier.domain.TournamentId
import turnier.domain.TournamentSettings
import turnier.domain.Withdrawal
import turnier.domain.WithdrawalReason


import turnier.domain.TournamentStatus
import turnier.infra.persistence.InMemoryTournamentRepository
import turnier.testsupport.InMemoryGameRepository
import turnier.testsupport.InMemoryRoundRepository
import turnier.testsupport.InMemoryTableConfirmationRepository
import turnier.testsupport.InMemoryTeamRepository
import turnier.testsupport.RecordingTournamentEvents
import turnier.testsupport.MutableClock
import turnier.vocabulary.ForbiddenException
import turnier.vocabulary.ErrorCode

import turnier.vocabulary.GameConcurrentModificationException
import turnier.vocabulary.InvalidFieldException
import turnier.vocabulary.NotFoundException
import turnier.vocabulary.TournamentNotActiveException
import turnier.vocabulary.TableCompletedException
import turnier.vocabulary.TableIncompleteException
import turnier.vocabulary.TeamWithdrawnException

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Use-case unit tests for confirm/retract (S6a, #105; ADR 0006) at the inbound-port
 * seam with in-memory doubles. Games are entered through [RecordGame], the real
 * write path, so their versions are the ones a team would have read.
 */
class ConfirmTableCommandTest {

    private val tournamentId = TournamentId("t-1")
    private val teamA = TeamId("team-a")
    private val teamB = TeamId("team-b")
    private val teamC = TeamId("team-c")
    private val tableKey = TableKey(tournamentId, 1, 1)

    private val tournamentRepository = InMemoryTournamentRepository()
    private val teamRepository = InMemoryTeamRepository()
    private val roundRepository = InMemoryRoundRepository()
    private val gameRepository = InMemoryGameRepository()
    private val confirmationRepository = InMemoryTableConfirmationRepository()
    private val clock = MutableClock(Instant.parse("2026-01-01T12:00:00Z"))

    private val recordGame: RecordGame =
        RecordGameCommand(
            tournamentRepository, roundRepository, teamRepository, gameRepository, confirmationRepository,
            RecordingTournamentEvents(),
        )
    private val confirmEvents = RecordingTournamentEvents()
    private val confirmTable: ConfirmTable =
        ConfirmTableCommand(
            roundRepository, tournamentRepository, teamRepository, gameRepository, confirmationRepository, clock, confirmEvents,
        )

    @BeforeEach
    fun setUp() {
        tournamentRepository.save(
            Tournament(
                id = tournamentId,
                ownerId = AdminUserId("admin-owner"),
                name = "Spring Classic",
                description = "",
                maxTeams = 16,
                settings = TournamentSettings(),
                status = TournamentStatus.ACTIVE,
                createdAt = Instant.parse("2026-01-01T12:00:00Z"),
                updatedAt = Instant.parse("2026-01-01T12:00:00Z"),
            ),
        )
        listOf(teamA, teamB, teamC).forEach { teamRepository.save(team(it)) }
        seat(teamA, teamB)
    }

    private fun team(id: TeamId) = Team(
        id = id,
        tournamentId = tournamentId,
        name = "Team ${id.value}",
        players = listOf(
            Player(PlayerId("${id.value}-p1"), tournamentId, id, "P1"),
            Player(PlayerId("${id.value}-p2"), tournamentId, id, "P2"),
        ),
    )

    private fun seat(first: TeamId, second: TeamId, third: TeamId? = null) {
        roundRepository.save(
            Round(RoundId("r-1"), tournamentId, 1, Pairing(listOf(Table(TableId(1), listOfNotNull(first, second, third))))),
        )
    }

    private fun principal(teamId: TeamId) = AuthenticatedTeam(teamId, tournamentId)

    /** Enters game [gameNumber] for its playing teams through the real write path. */
    private fun enterGame(gameNumber: Int) {
        val table = roundRepository.findByTournamentAndNumber(tournamentId, 1)!!.table(1)!!
        val (first, second) = table.playingTeams(gameNumber)
        recordGame.create(tournamentId, 1, 1, request(gameNumber, first, second), principal(first))
    }

    private fun request(gameNumber: Int, first: TeamId, second: TeamId, version: Int? = null) = GameWriteRequest(
        gameNumber = gameNumber,
        beschiss = false,
        version = version,
        teams = listOf(first, second).mapIndexed { i, id ->
            TeamResultInput(
                teamId = id,
                baseScore = if (i == 0) 60 else 40,
                players = listOf(
                    PlayerResultInput(PlayerId("${id.value}-p1"), 1 + i, TichuCall.NONE, 0),
                    PlayerResultInput(PlayerId("${id.value}-p2"), 3 + i, TichuCall.NONE, 0),
                ),
            )
        },
    )

    private fun enterAll(count: Int) = (1..count).forEach(::enterGame)

    /** The versions as stored now: what a team that just reloaded has seen. */
    private fun seen(count: Int) = (1..count).map { SeenGame(it, gameRepository.find(tableKey.game(it))!!.version) }

    private fun TableKey.game(n: Int) = turnier.domain.GameKey(tournamentId, roundNumber, tableNumber, n)

    private fun confirm(teamId: TeamId, seenGames: List<SeenGame> = seen(4)) =
        confirmTable.confirm(tableKey, seenGames, principal(teamId))

    private fun retract(teamId: TeamId) = confirmTable.retract(tableKey, principal(teamId))

    // ---- confirm ----------------------------------------------------------------

    @Test
    fun `the first confirmation moves the table to confirming, the second completes it`() {
        enterAll(4)

        val first = confirm(teamA)
        assertEquals(TableStatus.CONFIRMING, first.status)
        assertEquals(listOf(teamA), first.confirmedTeamIds)

        val second = confirm(teamB)
        assertEquals(TableStatus.COMPLETED, second.status)
        assertEquals(listOf(teamA, teamB), second.confirmedTeamIds)
    }

    @Test
    fun `confirming before every game is entered is rejected as incomplete`() {
        enterAll(3)

        assertFailsWith<TableIncompleteException> { confirm(teamA, seen(3)) }

        assertEquals(emptySet(), confirmationRepository.findByTable(tableKey))
    }

    @Test
    fun `a stale version is rejected and records nothing`() {
        enterAll(4)
        val stale = seen(4)
        recordGame.update(tournamentId, 1, 1, request(2, teamA, teamB, version = 1), principal(teamB))

        assertFailsWith<GameConcurrentModificationException> { confirm(teamA, stale) }

        assertEquals(emptySet(), confirmationRepository.findByTable(tableKey))
    }

    @Test
    fun `seen games that miss a game number are a stale view`() {
        enterAll(4)

        assertFailsWith<GameConcurrentModificationException> { confirm(teamA, seen(4).dropLast(1)) }
        assertFailsWith<GameConcurrentModificationException> { confirm(teamA, seen(4) + SeenGame(5, 1)) }
    }

    @Test
    fun `duplicate game numbers in the seen games are malformed`() {
        enterAll(4)

        val error = assertFailsWith<InvalidFieldException> { confirm(teamA, seen(4) + SeenGame(1, 1)) }
        assertEquals("games", error.field)
    }

    @Test
    fun `confirming twice succeeds and changes nothing, even with stale versions`() {
        enterAll(4)
        confirm(teamA)

        val again = confirm(teamA, emptyList())

        assertEquals(TableStatus.CONFIRMING, again.status)
        assertEquals(listOf(teamA), again.confirmedTeamIds)
    }

    @Test
    fun `a team not seated at the table is forbidden to confirm and retract`() {
        enterAll(4)

        assertFailsWith<ForbiddenException> { confirm(teamC) }
        assertFailsWith<ForbiddenException> { retract(teamC) }
    }

    @Test
    fun `an unknown round or table is not found`() {
        assertFailsWith<NotFoundException> { confirmTable.confirm(TableKey(tournamentId, 2, 1), emptyList(), principal(teamA)) }
        assertFailsWith<NotFoundException> { confirmTable.retract(TableKey(tournamentId, 1, 9), principal(teamA)) }
    }

    @Test
    fun `a path naming another tournament is not found`() {
        assertFailsWith<NotFoundException> {
            confirmTable.confirm(TableKey(TournamentId("t-other"), 1, 1), emptyList(), principal(teamA))
        }
    }

    // ---- retract ----------------------------------------------------------------

    @Test
    fun `retracting the last confirmation returns the table to playing and games are editable again`() {
        enterAll(4)
        confirm(teamA)

        val state = retract(teamA)

        assertEquals(TableStatus.PLAYING, state.status)
        assertEquals(emptyList(), state.confirmedTeamIds)
        recordGame.update(tournamentId, 1, 1, request(1, teamA, teamB, version = 1), principal(teamB))
    }

    @Test
    fun `retracting when not confirmed succeeds and changes nothing`() {
        enterAll(4)
        confirm(teamB)

        val state = retract(teamA)

        assertEquals(TableStatus.CONFIRMING, state.status)
        assertEquals(listOf(teamB), state.confirmedTeamIds)
    }

    @Test
    fun `retracting on a completed table is rejected`() {
        enterAll(4)
        confirm(teamA)
        confirm(teamB)

        assertFailsWith<TableCompletedException> { retract(teamA) }

        assertEquals(setOf(teamA, teamB), confirmationRepository.findByTable(tableKey))
    }

    // ---- live events ------------------------------------------------------------

    @Test
    fun `a confirmation publishes one table-confirmed event with the round and table`() {
        enterAll(4)

        confirm(teamA)

        assertEquals(
            listOf(TournamentEvent(TournamentEventType.TABLE_CONFIRMED, tournamentId, RoundId("r-1"), TableId(1))),
            confirmEvents.published,
        )
    }

    @Test
    fun `a retraction publishes one confirmation-retracted event`() {
        enterAll(4)
        confirm(teamA)

        retract(teamA)

        assertEquals(
            listOf(
                TournamentEvent(TournamentEventType.TABLE_CONFIRMED, tournamentId, RoundId("r-1"), TableId(1)),
                TournamentEvent(TournamentEventType.CONFIRMATION_RETRACTED, tournamentId, RoundId("r-1"), TableId(1)),
            ),
            confirmEvents.published,
        )
    }

    @Test
    fun `confirming twice or retracting when not confirmed publishes nothing more`() {
        enterAll(4)
        confirm(teamA)
        confirm(teamA, emptyList())
        retract(teamB)

        assertEquals(listOf(TournamentEventType.TABLE_CONFIRMED), confirmEvents.published.map { it.type })
    }

    @Test
    fun `a rejected confirmation publishes nothing`() {
        enterAll(3)

        assertFailsWith<TableIncompleteException> { confirm(teamA, seen(3)) }

        assertEquals(emptyList(), confirmEvents.published)
    }

    // ---- tournament status ------------------------------------------------------

    private fun setStatus(status: TournamentStatus) {
        tournamentRepository.save(tournamentRepository.findById(tournamentId)!!.copy(status = status))
    }

    @Test
    fun `confirm and retract are rejected once the tournament is no longer active`() {
        enterAll(4)
        confirm(teamA)
        confirm(teamB) // the table is now completed

        for (status in listOf(TournamentStatus.COMPLETED, TournamentStatus.PUBLISHED)) {
            setStatus(status)

            // Status beats TABLE_COMPLETED and the already-confirmed no-op.
            assertFailsWith<TournamentNotActiveException> { confirm(teamA) }
            assertFailsWith<TournamentNotActiveException> { retract(teamA) }
            assertFailsWith<TournamentNotActiveException> { retract(teamB) }
            assertEquals(setOf(teamA, teamB), confirmationRepository.findByTable(tableKey), "confirmations unchanged")
        }

        // A still-confirming table: the new confirmation is rejected too.
        confirmationRepository.remove(tableKey, teamB)
        assertFailsWith<TournamentNotActiveException> { confirm(teamB) }
        assertEquals(setOf(teamA), confirmationRepository.findByTable(tableKey), "confirmations unchanged")
    }

    // ---- trio -------------------------------------------------------------------

    @Test
    fun `a trio table needs all six games and completes with the third confirmation`() {
        seat(teamA, teamB, teamC)
        enterAll(4)
        assertFailsWith<TableIncompleteException> { confirm(teamA, seen(4)) }
        enterGame(5)
        enterGame(6)

        assertEquals(TableStatus.CONFIRMING, confirm(teamA, seen(6)).status)
        assertEquals(TableStatus.CONFIRMING, confirm(teamC, seen(6)).status)
        val last = confirm(teamB, seen(6))

        assertEquals(TableStatus.COMPLETED, last.status)
        assertEquals(listOf(teamA, teamB, teamC), last.confirmedTeamIds, "seat order")
    }

    // ---- withdrawal (ADR 0011) ----------------------------------------------------

    private fun withdraw(teamId: TeamId, roundNumber: Int) {
        val team = teamRepository.findById(teamId, tournamentId)!!
        teamRepository.save(
            team.copy(withdrawal = Withdrawal(WithdrawalReason.VOLUNTARY, ForfeitCompensation.FULL, roundNumber, Instant.parse("2026-01-01T12:00:00Z"), AdminUserId("admin-owner"))),
        )
    }

    @Test
    fun `the opponent confirms a table with two games entered and two forfeits, completing it`() {
        enterGame(1)
        enterGame(2)
        withdraw(teamA, 1)

        val state = confirmTable.confirm(tableKey, listOf(SeenGame(1, 1), SeenGame(2, 1)), principal(teamB))

        assertEquals(TableStatus.COMPLETED, state.status)
        assertEquals(listOf(teamB), state.confirmedTeamIds)
    }

    @Test
    fun `a withdrawn team cannot confirm or retract its table`() {
        withdraw(teamA, 1)

        val confirmEx = assertFailsWith<TeamWithdrawnException> { confirmTable.confirm(tableKey, emptyList(), principal(teamA)) }
        val retractEx = assertFailsWith<TeamWithdrawnException> { confirmTable.retract(tableKey, principal(teamA)) }

        assertEquals(ErrorCode.TEAM_WITHDRAWN, confirmEx.code)
        assertEquals(ErrorCode.TEAM_WITHDRAWN, retractEx.code)
    }
}
