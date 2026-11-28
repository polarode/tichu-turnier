package turnier.application.usecase

import turnier.application.api.AuthenticatedTeam
import turnier.application.api.GameWriteRequest
import turnier.application.api.PlayerResultInput
import turnier.application.api.RecordGame
import turnier.application.api.TeamResultInput
import turnier.domain.AdminUserId
import turnier.domain.ForfeitCompensation

import turnier.domain.GameKey
import turnier.domain.IdGenerator
import turnier.domain.PlayerId
import turnier.domain.Pairing
import turnier.domain.Round
import turnier.domain.RoundId
import turnier.domain.RoundRepository
import turnier.domain.Table
import turnier.domain.TableId
import turnier.domain.TableKey
import turnier.domain.TournamentEvent
import turnier.domain.TournamentEventType
import turnier.domain.Team
import turnier.domain.TeamId
import turnier.domain.TeamRepository
import turnier.domain.TichuCall
import turnier.domain.Tournament
import turnier.domain.TournamentId
import turnier.domain.TournamentRepository
import turnier.domain.TournamentSettings
import turnier.domain.TournamentStatus
import turnier.domain.Withdrawal
import turnier.domain.WithdrawalReason


import turnier.infra.persistence.InMemoryTournamentRepository
import turnier.testsupport.InMemoryGameRepository
import turnier.testsupport.InMemoryRoundRepository
import turnier.testsupport.InMemoryTableConfirmationRepository
import turnier.testsupport.InMemoryTeamRepository
import turnier.testsupport.RecordingTournamentEvents
import turnier.vocabulary.ErrorCode
import turnier.vocabulary.ForbiddenException
import turnier.vocabulary.GameNotFoundException
import turnier.vocabulary.GameConfirmedException
import turnier.vocabulary.GameConcurrentModificationException
import turnier.vocabulary.GameValidationException

import turnier.vocabulary.InvalidFieldException
import turnier.vocabulary.TeamWithdrawnException

import turnier.vocabulary.TournamentNotActiveException
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * Use-case unit tests for the team scoring API (#100), at the inbound-port seam
 * with in-memory doubles. Covers authorization (seat check), frozen-table
 * rejection, POST/PUT semantics, optimistic versioning and the team-roster
 * participant rule; engine-internal validation lives in GameScoringTest (#99).
 */
class RecordGameCommandTest {

    private val tournamentId = TournamentId("t-1")
    private val teamA = TeamId("team-a")
    private val teamB = TeamId("team-b")
    private val playerA1 = PlayerId("team-a-p1")
    private val playerA2 = PlayerId("team-a-p2")
    private val playerB1 = PlayerId("team-b-p1")
    private val playerB2 = PlayerId("team-b-p2")
    private val seatedPrincipal = AuthenticatedTeam(teamA, tournamentId)

    private fun gameKey() = GameKey(tournamentId, 1, 1, 1)

    private val tournamentRepository = InMemoryTournamentRepository()
    private val teamRepository = InMemoryTeamRepository()
    private val roundRepository = InMemoryRoundRepository()
    private val gameRepository = InMemoryGameRepository()
    private val confirmationRepository = InMemoryTableConfirmationRepository()

    private val tournamentEvents = RecordingTournamentEvents()

    private val recordGame: RecordGame = RecordGameCommand(
        tournamentRepository,
        roundRepository,
        teamRepository,
        gameRepository,
        confirmationRepository,
        tournamentEvents,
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
        teamRepository.save(team(teamA, "Team Alpha", playerA1, playerA2))
        teamRepository.save(team(teamB, "Team Beta", playerB1, playerB2))
        roundRepository.save(round(1))
    }

    private fun team(id: TeamId, name: String, p1: PlayerId, p2: PlayerId) = Team(
        id = id,
        tournamentId = tournamentId,
        name = name,
        players = listOf(
            turnier.domain.Player(p1, tournamentId, id, "P1 of $name"),
            turnier.domain.Player(p2, tournamentId, id, "P2 of $name"),
        ),
    )

    private fun round(number: Int) = Round(
        id = RoundId("r-$number"),
        tournamentId = tournamentId,
        number = number,
        pairing = Pairing(tables = listOf(Table(TableId(1), listOf(teamA, teamB)))),
    )

    private fun validRequest(
        gameNumber: Int = 1,
        version: Int? = null,
        beschiss: Boolean = false,
    ) = GameWriteRequest(
        gameNumber = gameNumber,
        beschiss = beschiss,
        version = version,
        teams = listOf(
            TeamResultInput(
                teamId = teamA,
                baseScore = 55,
                players = listOf(
                    PlayerResultInput(playerA1, 1, TichuCall.SMALL, 0),
                    PlayerResultInput(playerA2, 3, TichuCall.NONE, 0),
                ),
            ),
            TeamResultInput(
                teamId = teamB,
                baseScore = 45,
                players = listOf(
                    PlayerResultInput(playerB1, 2, TichuCall.NONE, 0),
                    PlayerResultInput(playerB2, 4, TichuCall.NONE, 0),
                ),
            ),
        ),
    )

    private fun create(request: GameWriteRequest = validRequest(), principal: AuthenticatedTeam = seatedPrincipal) =
        recordGame.create(tournamentId, 1, 1, request, principal)

    private fun update(request: GameWriteRequest, principal: AuthenticatedTeam = seatedPrincipal) =
        recordGame.update(tournamentId, 1, 1, request, principal)

    // ---- create ---------------------------------------------------------------

    @Test
    fun `creating a game returns version 1 and the derived outcome`() {
        val recorded = create()

        assertEquals(1, recorded.version)
        assertEquals(1, recorded.gameNumber)
        assertEquals(setOf(playerA1), recorded.outcome.tichuSuccesses, "SMALL call finished first")
        assertNull(recorded.outcome.doubleWinTeam)
        assertEquals(155, recorded.outcome.teamPoints[teamA], "base 55 + 100 small bonus")
        assertEquals(45, recorded.outcome.teamPoints[teamB])
        assertEquals(2, recorded.outcome.victoryPoints[teamA])
        assertEquals(0, recorded.outcome.victoryPoints[teamB])
    }

    @Test
    fun `a second POST on the same game slot is rejected as already existing`() {
        create()

        assertFailsWith<turnier.vocabulary.GameAlreadyExistsException> { create(validRequest(beschiss = true)) }

        assertEquals(1, gameRepository.find(gameKey())!!.version)
    }

    @Test
    fun `a team not seated at the table is rejected`() {
        val outsider = AuthenticatedTeam(TeamId("team-x"), tournamentId)
        teamRepository.save(team(TeamId("team-x"), "Team X", PlayerId("team-x-p1"), PlayerId("team-x-p2")))

        assertFailsWith<ForbiddenException> { create(principal = outsider) }

        assertNull(gameRepository.find(gameKey()), "nothing was written")
    }

    @Test
    fun `the submitted teams must be the table's playing teams`() {
        val teamC = TeamId("team-c")
        teamRepository.save(team(teamC, "Team C", PlayerId("team-c-p1"), PlayerId("team-c-p2")))
        val wrongTeams = validRequest().let { request ->
            request.copy(teams = listOf(
                request.teams[0],
                request.teams[1].copy(teamId = teamC),
            ))
        }

        assertFailsWith<GameValidationException> { create(wrongTeams) }

        assertNull(gameRepository.find(gameKey()))
    }

    @Test
    fun `participants must be players of their team`() {
        val intruder = validRequest().let { request ->
            request.copy(teams = listOf(
                request.teams[0].copy(players = listOf(
                    request.teams[0].players[0],
                    request.teams[0].players[1].copy(playerId = playerB1),
                )),
                request.teams[1],
            ))
        }

        assertFailsWith<GameValidationException> { create(intruder) }
    }

    @Test
    fun `game number must be 1 to 4`() {
        assertFailsWith<InvalidFieldException> { create(validRequest(gameNumber = 5)) }
    }

    @Test
    fun `the game's tournament settings govern scoring`() {
        tournamentRepository.save(
            tournamentRepository.findById(tournamentId)!!.copy(
                settings = TournamentSettings(grandTichuBonus = 100),
            ),
        )
        val withGrand = validRequest().let { request ->
            request.copy(teams = listOf(
                request.teams[0],
                request.teams[1].copy(players = listOf(
                    request.teams[1].players[0],
                    request.teams[1].players[1].copy(call = TichuCall.GRAND),
                )),
            ))
        }

        // B2 finished fourth, so the grand call failed: base 45 - the configured 100.
        assertEquals(-55, create(withGrand).outcome.teamPoints[teamB])
    }

    @Test
    fun `a PUT without a version is rejected`() {
        assertFailsWith<InvalidFieldException> { update(validRequest(version = null)) }
    }

    @Test
    fun `a POST carrying a version is rejected - version is PUT-only`() {
        assertFailsWith<InvalidFieldException> { create(validRequest(version = 1)) }
    }

    // ---- update ---------------------------------------------------------------

    @Test
    fun `editing a game bumps the version and re-derives the outcome`() {
        create()

        val recorded = update(validRequest(version = 1).copy(beschiss = true))

        assertEquals(2, recorded.version)
        assertEquals(true, gameRepository.find(gameKey())!!.beschiss)
    }

    @Test
    fun `a PUT to an uncreated game is not found`() {
        assertFailsWith<GameNotFoundException> { update(validRequest(version = 1)) }
    }

    @Test
    fun `a stale version loses - first commit wins`() {
        create()

        val first = update(validRequest(version = 1))
        assertEquals(2, first.version)

        assertFailsWith<GameConcurrentModificationException> { update(validRequest(version = 1)) }

        assertEquals(2, gameRepository.find(gameKey())!!.version, "stale writer changed nothing")
    }

    // ---- live events ------------------------------------------------------------

    private val gameRecorded = TournamentEvent(
        TournamentEventType.GAME_RECORDED,
        tournamentId,
        RoundId("r-1"),
        TableId(1),
    )

    @Test
    fun `creating a game publishes one game recorded event for its round and table`() {
        create()

        assertEquals(listOf(gameRecorded), tournamentEvents.published)
    }

    @Test
    fun `editing a game publishes a game recorded event`() {
        create()
        tournamentEvents.published.clear()

        update(validRequest(version = 1, beschiss = true))

        assertEquals(listOf(gameRecorded), tournamentEvents.published)
    }

    @Test
    fun `a rejected game publishes nothing`() {
        assertFailsWith<InvalidFieldException> { create(validRequest(gameNumber = 5)) }

        assertEquals(emptyList(), tournamentEvents.published)
    }

    // ---- freeze (ADR 0006) --------------------------------------------------------

    private fun confirmBy(team: TeamId) = team.let {
        confirmationRepository.add(TableKey(tournamentId, 1, 1), it, Instant.parse("2026-01-01T13:00:00Z"))
    }

    @Test
    fun `creating a game at a confirming table is rejected as confirmed`() {
        confirmBy(teamB)

        assertFailsWith<GameConfirmedException> { create() }

        assertNull(gameRepository.find(gameKey()))
    }

    @Test
    fun `editing a game is rejected as confirmed while confirming and once completed`() {
        create()
        confirmBy(teamA)

        assertFailsWith<GameConfirmedException> { update(validRequest(version = 1)) }

        confirmBy(teamB)
        assertFailsWith<GameConfirmedException> { update(validRequest(version = 1)) }
        assertEquals(1, gameRepository.find(gameKey())!!.version, "nothing changed")
    }

    // ---- tournament status ------------------------------------------------------

    private fun setStatus(status: TournamentStatus) {
        tournamentRepository.save(tournamentRepository.findById(tournamentId)!!.copy(status = status))
    }

    @Test
    fun `games are rejected once the tournament is no longer active`() {
        create()
        // Fully confirmed table: the status check must win over GAME_CONFIRMED.
        confirmBy(teamA)
        confirmBy(teamB)

        for (status in listOf(TournamentStatus.COMPLETED, TournamentStatus.PUBLISHED)) {
            setStatus(status)

            val createError = assertFailsWith<TournamentNotActiveException> { create(validRequest(gameNumber = 2)) }
            assertEquals(ErrorCode.TOURNAMENT_NOT_ACTIVE, createError.code)
            assertNull(gameRepository.find(GameKey(tournamentId, 1, 1, 2)), "nothing was created")

            val updateError = assertFailsWith<TournamentNotActiveException> { update(validRequest(version = 1, beschiss = true)) }
            assertEquals(ErrorCode.TOURNAMENT_NOT_ACTIVE, updateError.code)
            assertEquals(1, gameRepository.find(gameKey())!!.version, "stored game is unchanged")
            assertEquals(false, gameRepository.find(gameKey())!!.beschiss, "stored game is unchanged")
        }
    }

    // ---- trio table -------------------------------------------------------------

    private val teamC = TeamId("team-c")
    private val playerC1 = PlayerId("team-c-p1")
    private val playerC2 = PlayerId("team-c-p2")

    /** Seats A/B/C at a trio table: 1 AB, 2 AC, 3 BC, 4 AB, 5 AC, 6 BC. */
    private fun seatTrio() {
        teamRepository.save(team(teamC, "Team Gamma", playerC1, playerC2))
        roundRepository.save(
            round(1).copy(pairing = Pairing(tables = listOf(Table(TableId(1), listOf(teamA, teamB, teamC))))),
        )
    }

    private val rosters = mapOf(teamA to (playerA1 to playerA2), teamB to (playerB1 to playerB2), teamC to (playerC1 to playerC2))

    /** A valid game between [first] and [second]: [first] wins with a successful small Tichu. */
    private fun trioRequest(gameNumber: Int, first: TeamId, second: TeamId) = GameWriteRequest(
        gameNumber = gameNumber,
        beschiss = false,
        version = null,
        teams = listOf(
            TeamResultInput(first, 55, listOf(
                PlayerResultInput(rosters.getValue(first).first, 1, TichuCall.SMALL, 0),
                PlayerResultInput(rosters.getValue(first).second, 3, TichuCall.NONE, 0),
            )),
            TeamResultInput(second, 45, listOf(
                PlayerResultInput(rosters.getValue(second).first, 2, TichuCall.NONE, 0),
                PlayerResultInput(rosters.getValue(second).second, 4, TichuCall.NONE, 0),
            )),
        ),
    )

    @Test
    fun `a trio table records six games with the playing teams switching per game`() {
        seatTrio()
        val schedule = listOf(teamA to teamB, teamA to teamC, teamB to teamC, teamA to teamB, teamA to teamC, teamB to teamC)

        schedule.forEachIndexed { index, (first, second) -> create(trioRequest(index + 1, first, second)) }

        assertEquals(
            schedule.map { (first, second) -> setOf(first, second) },
            (1..6).map { n -> gameRepository.find(GameKey(tournamentId, 1, 1, n))!!.let { setOf(it.team1, it.team2) } },
        )
    }

    @Test
    fun `a trio table has no seventh game`() {
        seatTrio()

        assertFailsWith<InvalidFieldException> { create(trioRequest(7, teamA, teamB)) }
    }

    @Test
    fun `a wrong pair for the trio game number is rejected`() {
        seatTrio()

        // Game 1 is A vs B; C sits it out.
        val ex = assertFailsWith<GameValidationException> { create(trioRequest(1, teamA, teamC)) }

        assertEquals("teams", ex.field)
        assertNull(gameRepository.find(gameKey()))
    }

    @Test
    fun `trio participants are limited to the playing teams' players`() {
        seatTrio()
        // Game 2 is A vs C; a player of the sitting-out team B slips in under A.
        val intruder = trioRequest(2, teamA, teamC).let { request ->
            request.copy(teams = listOf(
                request.teams[0].copy(players = listOf(request.teams[0].players[0], request.teams[0].players[1].copy(playerId = playerB1))),
                request.teams[1],
            ))
        }

        val ex = assertFailsWith<GameValidationException> { create(intruder) }

        assertEquals("players", ex.field)
    }

    @Test
    fun `a team sitting out a trio game may still record it`() {
        seatTrio()

        val recorded = create(trioRequest(1, teamA, teamB), principal = AuthenticatedTeam(teamC, tournamentId))

        assertEquals(1, recorded.gameNumber)
    }

    @Test
    fun `a team not seated at the trio table is rejected`() {
        seatTrio()
        val outsider = TeamId("team-x")
        teamRepository.save(team(outsider, "Team X", PlayerId("team-x-p1"), PlayerId("team-x-p2")))

        assertFailsWith<ForbiddenException> {
            create(trioRequest(1, teamA, teamB), principal = AuthenticatedTeam(outsider, tournamentId))
        }
    }

    // ---- withdrawal (ADR 0011) ----------------------------------------------------

    private fun withdraw(teamId: TeamId, roundNumber: Int) {
        val team = teamRepository.findById(teamId, tournamentId)!!
        teamRepository.save(
            team.copy(withdrawal = Withdrawal(WithdrawalReason.VOLUNTARY, ForfeitCompensation.FULL, roundNumber, Instant.parse("2026-01-01T12:00:00Z"), AdminUserId("admin-owner"))),
        )
    }

    @Test
    fun `a withdrawn team cannot record a game`() {
        withdraw(teamA, 1)

        val ex = assertFailsWith<TeamWithdrawnException> { create() }

        assertEquals(ErrorCode.TEAM_WITHDRAWN, ex.code)
        assertNull(gameRepository.find(gameKey()), "nothing was written")
    }

    @Test
    fun `the opponent cannot record a forfeit game against a withdrawn team`() {
        create(validRequest(gameNumber = 1))
        create(validRequest(gameNumber = 2))
        withdraw(teamA, 1)

        val ex = assertFailsWith<TeamWithdrawnException> {
            create(validRequest(gameNumber = 3), principal = AuthenticatedTeam(teamB, tournamentId))
        }

        assertEquals(ErrorCode.TEAM_WITHDRAWN, ex.code)
        assertNull(gameRepository.find(GameKey(tournamentId, 1, 1, 3)), "game 3 is a forfeit and stays unrecorded")
    }

    @Test
    fun `the opponent cannot edit a played game against a withdrawn team`() {
        create(validRequest(gameNumber = 1))
        withdraw(teamA, 1)

        val ex = assertFailsWith<TeamWithdrawnException> {
            update(validRequest(gameNumber = 1, version = 1), principal = AuthenticatedTeam(teamB, tournamentId))
        }

        assertEquals(ErrorCode.TEAM_WITHDRAWN, ex.code)
        assertEquals(1, gameRepository.find(GameKey(tournamentId, 1, 1, 1))!!.version, "the played game stands unchanged")
    }

    @Test
    fun `at a trio table the two active teams can still record their game`() {
        seatTrio()
        withdraw(teamA, 1)

        val recorded = create(trioRequest(3, teamB, teamC), principal = AuthenticatedTeam(teamB, tournamentId))

        assertEquals(3, recorded.gameNumber)
    }
}
