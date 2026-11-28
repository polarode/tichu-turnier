package turnier.application.usecase

import turnier.testsupport.InMemoryAdminUserRepository
import turnier.domain.AdminUserId
import turnier.domain.ForfeitCompensation
import turnier.domain.GameKey
import turnier.domain.IdGenerator
import turnier.domain.Pairing
import turnier.domain.Round
import turnier.domain.RoundId
import turnier.domain.Table
import turnier.domain.TableId
import turnier.domain.TableKey
import turnier.domain.TeamId
import turnier.domain.Tournament
import turnier.domain.TournamentId
import turnier.domain.TournamentSettings
import turnier.domain.TournamentEvent
import turnier.domain.TournamentEventType
import turnier.domain.TournamentStatus
import turnier.domain.Withdrawal
import turnier.domain.WithdrawalReason
import turnier.infra.persistence.InMemoryTournamentRepository
import turnier.testsupport.InMemoryCoOrganizerRepository
import turnier.testsupport.InMemoryGameRepository
import turnier.testsupport.InMemoryRoundRepository
import turnier.testsupport.InMemoryTableConfirmationRepository
import turnier.testsupport.InMemoryTeamRepository
import turnier.testsupport.RecordingTournamentEvents
import turnier.testsupport.baseScoreGame
import turnier.testsupport.teamOf
import turnier.vocabulary.ErrorCode
import turnier.vocabulary.NotFoundException
import turnier.vocabulary.RoundIncompleteException
import turnier.vocabulary.TooFewActiveTeamsException
import turnier.vocabulary.TotalRoundsReachedException
import turnier.vocabulary.TournamentNotActiveException
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Use-case tests for starting the next round (S7b, #115): round n+1 is drawn
 * from the current Standings by Swiss pairing, only once every table of the
 * current round is completed and while rounds remain.
 */
class StartNextRoundCommandTest {

    private val tournamentId = TournamentId("t-1")
    private val owner = AdminUserId("admin-owner")
    private val now = Instant.parse("2026-01-01T12:00:00Z")

    private val tournamentRepository = InMemoryTournamentRepository()
    private val teamRepository = InMemoryTeamRepository()
    private val roundRepository = InMemoryRoundRepository()
    private val gameRepository = InMemoryGameRepository()
    private val confirmationRepository = InMemoryTableConfirmationRepository()
    private val idGenerator = object : IdGenerator {
        private var counter = 0
        override fun newId(): String = "id-${++counter}"
    }

    private val startEvents = RecordingTournamentEvents()
    private fun commandWith(random: Random) = StartNextRoundCommand(
        tournamentRepository,
        TournamentAccess(tournamentRepository, InMemoryCoOrganizerRepository(), InMemoryAdminUserRepository()),
        teamRepository,
        roundRepository,
        PlayedRoundsReader(roundRepository, gameRepository, confirmationRepository, teamRepository),
        idGenerator,
        random,
        startEvents,
    )
    private val command = commandWith(Random(7))

    private fun tournament(
        status: TournamentStatus = TournamentStatus.ACTIVE,
        totalRounds: Int = 4,
        shuffledTables: Boolean = false,
    ) =
        tournamentRepository.save(
            Tournament(
                tournamentId, owner, "Spring Classic", "", 16,
                TournamentSettings(totalRounds = totalRounds, shuffledTables = shuffledTables), status, now, now,
            ),
        )

    private fun teams(vararg ids: String) = ids.forEach { teamRepository.save(teamOf(tournamentId, it)) }

    private fun round(number: Int, vararg tables: List<String>) = roundRepository.save(
        Round(
            RoundId("r-$number"),
            tournamentId,
            number,
            Pairing(tables.mapIndexed { i, seated -> Table(TableId(i + 1), seated.map(::TeamId)) }),
        ),
    )

    /**
     * Enters every scheduled game of [tableNumber] in [roundNumber], won by the
     * playing team seated first with [base] of the 100 base points, then confirms
     * it for every seated team when [confirmed].
     */
    private fun play(roundNumber: Int, tableNumber: Int, base: Int = 70, confirmed: Boolean = true) {
        val table = roundRepository.findByTournamentAndNumber(tournamentId, roundNumber)!!.table(tableNumber)!!
        table.schedule.forEach { scheduled ->
            val (first, second) = scheduled.playingTeams
            gameRepository.create(baseScoreGame(GameKey(tournamentId, roundNumber, tableNumber, scheduled.gameNumber), first, second, base))
        }
        if (confirmed) {
            table.seatedTeams.forEach { confirmationRepository.add(TableKey(tournamentId, roundNumber, tableNumber), it, now) }
        }
    }

    @Test
    fun `an even round is drawn from the standings in standings order`() {
        tournament()
        teams("a", "b", "c", "d")
        round(1, listOf("a", "b"), listOf("c", "d"))
        play(1, 1, base = 70)
        play(1, 2, base = 60)

        val next = command.start(tournamentId, owner)

        // Standings: a (8 VP, 280 TP), c (8, 240), d (0, 160), b (0, 120). Adjacent
        // pairing would be a-c, d-b — no rematch, so it stands.
        assertEquals(2, next.number)
        assertEquals(
            listOf(listOf(TeamId("a"), TeamId("c")), listOf(TeamId("d"), TeamId("b"))),
            next.pairing.tables.map { it.seatedTeams },
        )
        assertEquals(next, roundRepository.findByTournamentAndNumber(tournamentId, 2))
    }

    /** Withdraws team [id] as of [roundNumber], keeping the rest of the team as stored. */
    private fun withdraw(id: String, roundNumber: Int, reason: WithdrawalReason = WithdrawalReason.VOLUNTARY) {
        val team = teamRepository.findById(TeamId(id), tournamentId)!!
        teamRepository.save(
            team.copy(withdrawal = Withdrawal(reason, ForfeitCompensation.NONE, roundNumber, now, owner)),
        )
    }

    @Test
    fun `a disqualified team is not drawn into the next round`() {
        tournament()
        teams("a", "b", "c", "d", "e")
        round(1, listOf("a", "b"), listOf("c", "d", "e"))
        play(1, 1, base = 70)
        play(1, 2, base = 60)
        withdraw("e", 1, WithdrawalReason.DISQUALIFIED)

        val next = command.start(tournamentId, owner)

        assertEquals(2, next.pairing.tables.size)
        assertEquals(false, next.pairing.tables.any { it.isTrio })
        assertEquals(false, next.pairing.tables.any { TeamId("e") in it.seatedTeams })
    }

    @Test
    fun `fewer than two active teams refuse the draw`() {
        tournament()
        teams("a", "b", "c")
        round(1, listOf("a", "b", "c"))
        withdraw("a", 1)
        withdraw("b", 1)
        confirmationRepository.add(TableKey(tournamentId, 1, 1), TeamId("c"), now)

        val ex = assertFailsWith<TooFewActiveTeamsException> { command.start(tournamentId, owner) }

        assertEquals(ErrorCode.TOO_FEW_ACTIVE_TEAMS, ex.code)
        assertEquals(null, roundRepository.findByTournamentAndNumber(tournamentId, 2))
    }

    @Test
    fun `a table whose withdrawn team is left to the opponent alone counts as complete`() {
        tournament()
        teams("a", "b", "c", "d")
        round(1, listOf("a", "b"), listOf("c", "d"))
        play(1, 1, confirmed = false)
        confirmationRepository.add(TableKey(tournamentId, 1, 1), TeamId("b"), now)
        withdraw("a", 1)
        play(1, 2)

        val next = command.start(tournamentId, owner)

        assertEquals(2, next.number)
    }

    // ---- live events ------------------------------------------------------------

    @Test
    fun `advancing publishes one round-started event for the new round`() {
        tournament()
        teams("a", "b")
        round(1, listOf("a", "b"))
        play(1, 1)

        command.start(tournamentId, owner)

        val round2 = roundRepository.findByTournamentAndNumber(tournamentId, 2)!!
        assertEquals(
            listOf(TournamentEvent(TournamentEventType.ROUND_STARTED, tournamentId, round2.id)),
            startEvents.published,
        )
    }

    @Test
    fun `advancing while the current round is incomplete publishes nothing`() {
        tournament()
        teams("a", "b", "c", "d")
        round(1, listOf("a", "b"), listOf("c", "d"))
        play(1, 1)
        play(1, 2, confirmed = false)

        assertFailsWith<RoundIncompleteException> { command.start(tournamentId, owner) }

        assertEquals(emptyList(), startEvents.published)
    }

    @Test
    fun `advancing past the last round publishes nothing`() {
        tournament(totalRounds = 1)
        teams("a", "b")
        round(1, listOf("a", "b"))
        play(1, 1)

        assertFailsWith<TotalRoundsReachedException> { command.start(tournamentId, owner) }

        assertEquals(emptyList(), startEvents.published)
    }

    @Test
    fun `advancing an inactive tournament publishes nothing`() {
        tournament(TournamentStatus.SETUP)

        assertFailsWith<TournamentNotActiveException> { command.start(tournamentId, owner) }

        assertEquals(emptyList(), startEvents.published)
    }

    @Test
    fun `pairs around rematches from every previous round`() {
        tournament()
        teams("a", "b", "c", "d")
        round(1, listOf("a", "b"), listOf("c", "d"))
        play(1, 1, base = 70)
        play(1, 2, base = 60)
        round(2, listOf("a", "c"), listOf("b", "d"))
        play(2, 1, base = 60)
        play(2, 2, base = 70)

        val next = command.start(tournamentId, owner)

        // Standings a (16 VP, 520 TP), then b and c tied (8, 400; b first by name), d (0, 280).
        // Adjacent a-b and c-d are round-1 rematches and a-c a round-2 one: a-d, b-c is the only clean pairing.
        assertEquals(
            listOf(listOf(TeamId("a"), TeamId("d")), listOf(TeamId("b"), TeamId("c"))),
            next.pairing.tables.map { it.seatedTeams },
        )
    }

    @Test
    fun `with shuffled tables on, the drawn round seats the same matchups out of standings order`() {
        tournament(shuffledTables = true)
        teams("a", "b", "c", "d")
        round(1, listOf("a", "b"), listOf("c", "d"))
        play(1, 1, base = 70)
        play(1, 2, base = 60)

        val next = commandWith(Random(1)).start(tournamentId, owner)

        // Same standings as the even round above (a-c, d-b in standings order); Random(1) seats d-b first.
        assertEquals(
            listOf(listOf(TeamId("a"), TeamId("c")), listOf(TeamId("d"), TeamId("b"))).toSet(),
            next.pairing.tables.map { it.seatedTeams }.toSet(),
        )
        assertEquals(
            listOf(listOf(TeamId("d"), TeamId("b")), listOf(TeamId("a"), TeamId("c"))),
            next.pairing.tables.map { it.seatedTeams },
        )
    }

    @Test
    fun `an odd round seats the bottom three of the standings at the trio table`() {
        tournament()
        teams("a", "b", "c", "d", "e")
        round(1, listOf("a", "b"), listOf("c", "d", "e"))
        play(1, 1, base = 70)
        play(1, 2, base = 60)

        val next = command.start(tournamentId, owner)

        // Trio games are won by the first-seated playing team (schedule 1 CD, 2 CE, 3 DE, ...):
        // c 8 VP (240 TP), d 4 VP (200), e 0 VP (160); table 1: a 8 VP (280), b 0 VP (120).
        // Standings a, c, d, e, b → the bottom three d, e, b sit at the trio, last.
        assertEquals(
            listOf(listOf(TeamId("a"), TeamId("c")), listOf(TeamId("d"), TeamId("e"), TeamId("b"))),
            next.pairing.tables.map { it.seatedTeams },
        )
        assertEquals(true, next.pairing.tables.last().isTrio)
    }

    @Test
    fun `advancing waits until every table of the current round is completed`() {
        tournament()
        teams("a", "b", "c", "d")
        round(1, listOf("a", "b"), listOf("c", "d"))
        play(1, 1)
        play(1, 2, confirmed = false)

        val ex = assertFailsWith<RoundIncompleteException> { command.start(tournamentId, owner) }

        assertEquals(ErrorCode.ROUND_INCOMPLETE, ex.code)
        assertEquals(null, roundRepository.findByTournamentAndNumber(tournamentId, 2))
    }

    @Test
    fun `the last round cannot be followed by another`() {
        tournament(totalRounds = 1)
        teams("a", "b")
        round(1, listOf("a", "b"))
        play(1, 1)

        val ex = assertFailsWith<TotalRoundsReachedException> { command.start(tournamentId, owner) }

        assertEquals(ErrorCode.TOTAL_ROUNDS_REACHED, ex.code)
    }

    @Test
    fun `only an active tournament advances`() {
        for (status in listOf(TournamentStatus.SETUP, TournamentStatus.COMPLETED)) {
            tournament(status)

            val ex = assertFailsWith<TournamentNotActiveException> { command.start(tournamentId, owner) }
            assertEquals(ErrorCode.TOURNAMENT_NOT_ACTIVE, ex.code)
        }
    }

    @Test
    fun `a foreign admin cannot advance another admin's tournament`() {
        tournament()
        teams("a", "b")
        round(1, listOf("a", "b"))
        play(1, 1)

        assertFailsWith<NotFoundException> { command.start(tournamentId, AdminUserId("admin-intruder")) }
        assertEquals(null, roundRepository.findByTournamentAndNumber(tournamentId, 2))
        assertEquals(emptyList(), startEvents.published)
    }
}
