package turnier.application.usecase

import turnier.testsupport.InMemoryAdminUserRepository
import turnier.domain.AdminUserId
import turnier.domain.Game
import turnier.domain.GameKey
import turnier.domain.Highlight
import turnier.domain.HighlightMetric
import turnier.domain.Pairing
import turnier.domain.Player
import turnier.domain.PlayerId
import turnier.domain.PlayerResult
import turnier.domain.Round
import turnier.domain.RoundId
import turnier.domain.Table
import turnier.domain.TableId
import turnier.domain.TableKey
import turnier.domain.Team
import turnier.domain.TeamId
import turnier.domain.TeamResult
import turnier.domain.TeamStatistics
import turnier.domain.TeamTrend
import turnier.domain.TichuCall
import turnier.domain.Tournament
import turnier.domain.TournamentId
import turnier.domain.TournamentSettings
import turnier.domain.TournamentStatus
import turnier.domain.ForfeitCompensation
import turnier.domain.Withdrawal
import turnier.domain.WithdrawalReason
import turnier.domain.TrendPoint
import turnier.application.api.TeamStatisticsEntry
import turnier.application.api.TournamentStatistics
import turnier.infra.persistence.InMemoryTournamentRepository
import turnier.testsupport.InMemoryCoOrganizerRepository
import turnier.testsupport.InMemoryGameRepository
import turnier.testsupport.InMemoryRoundRepository
import turnier.testsupport.InMemoryTableConfirmationRepository
import turnier.testsupport.InMemoryTeamRepository
import turnier.vocabulary.ErrorCode
import turnier.vocabulary.NotFoundException
import turnier.vocabulary.TournamentNotStartedException
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * Use-case tests for the admin's statistics read: the tournament's teams, rounds and
 * games fed into the Team Statistics, Highlights and Team Trends (GLOSSARY.md),
 * scoped to the owning admin.
 */
class GetStatisticsQueryTest {

    private val tournamentId = TournamentId("t-1")
    private val owner = AdminUserId("admin-owner")
    private val now = Instant.parse("2026-01-01T12:00:00Z")

    private val tournamentRepository = InMemoryTournamentRepository()
    private val teamRepository = InMemoryTeamRepository()
    private val roundRepository = InMemoryRoundRepository()
    private val gameRepository = InMemoryGameRepository()
    private val confirmationRepository = InMemoryTableConfirmationRepository()

    private val query = GetStatisticsQuery(
        TournamentAccess(tournamentRepository, InMemoryCoOrganizerRepository(), InMemoryAdminUserRepository()),
        teamRepository,
        PlayedRoundsReader(roundRepository, gameRepository, confirmationRepository, teamRepository),
    )

    private fun team(id: String, name: String) = teamRepository.save(
        Team(
            TeamId(id),
            tournamentId,
            name,
            listOf(
                Player(PlayerId("$id-1"), tournamentId, TeamId(id), "$name one"),
                Player(PlayerId("$id-2"), tournamentId, TeamId(id), "$name two"),
            ),
        ),
    )

    @BeforeEach
    fun setUp() {
        tournamentRepository.save(
            Tournament(tournamentId, owner, "Spring Classic", "", 16, TournamentSettings(), TournamentStatus.ACTIVE, now, now),
        )
        team("a", "Falcons")
        team("b", "Owls")
        roundRepository.save(
            Round(RoundId("r-1"), tournamentId, 1, Pairing(listOf(Table(TableId(1), listOf(TeamId("a"), TeamId("b")))))),
        )
        // Four games; Falcons' first player calls and makes a grand Tichu every time.
        // Falcons win each game 60 to 40 with finishes 1+3 against 2+4, so 2 VP per game.
        (1..4).forEach { gameNumber ->
            gameRepository.create(
                Game.record(
                    GameKey(tournamentId, 1, 1, gameNumber),
                    listOf(
                        TeamResult(TeamId("a"), 60, listOf(
                            PlayerResult(PlayerId("a-1"), 1, TichuCall.GRAND, 0),
                            PlayerResult(PlayerId("a-2"), 3, TichuCall.NONE, 0),
                        )),
                        TeamResult(TeamId("b"), 40, listOf(
                            PlayerResult(PlayerId("b-1"), 2, TichuCall.NONE, 0),
                            PlayerResult(PlayerId("b-2"), 4, TichuCall.NONE, 0),
                        )),
                    ),
                    beschiss = false,
                    settings = TournamentSettings(),
                ),
            )
        }
    }

    private fun confirm(vararg teamIds: String) = teamIds.forEach {
        confirmationRepository.add(TableKey(tournamentId, 1, 1), TeamId(it), now)
    }

    @Test
    fun `a completed table's statistics carry the team names, highlights and trends`() {
        confirm("a", "b")

        assertEquals(
            TournamentStatistics(
                teams = listOf(
                    TeamStatisticsEntry("Falcons", TeamStatistics(TeamId("a"), 0, 4, 0, 0.0, 0, 4, 0, 0, 130.0), null),
                    TeamStatisticsEntry("Owls", TeamStatistics(TeamId("b"), 0, 0, 0, 0.0, 0, 0, 0, 0, null), null),
                ),
                highlights = listOf(
                    Highlight(HighlightMetric.SUCCESSFUL_TICHU, 4.0, listOf(TeamId("a"))),
                    Highlight(HighlightMetric.TICHU_CALLS, 4.0, listOf(TeamId("a"))),
                    Highlight(HighlightMetric.GOOD_HORSE, 130.0, listOf(TeamId("a"))),
                ),
                trends = listOf(
                    TeamTrend(TeamId("a"), listOf(TrendPoint(1, 8))),
                    TeamTrend(TeamId("b"), listOf(TrendPoint(1, 0))),
                ),
            ),
            query.get(tournamentId, owner),
        )
    }

    @Test
    fun `the organizer still reads the statistics after finishing and after publishing`() {
        confirm("a", "b")

        listOf(TournamentStatus.COMPLETED, TournamentStatus.PUBLISHED).forEach { status ->
            tournamentRepository.save(tournamentRepository.findById(tournamentId)!!.copy(status = status))

            val falcons = query.get(tournamentId, owner).teams.first()
            assertEquals("Falcons", falcons.teamName, "status $status")
            assertEquals(4, falcons.statistics.successfulGrandTichu, "status $status")
        }
    }

    @Test
    fun `a disqualified team's entry carries the withdrawal reason`() {
        val owls = teamRepository.findById(TeamId("b"), tournamentId)!!
        teamRepository.save(
            owls.copy(withdrawal = Withdrawal(WithdrawalReason.DISQUALIFIED, ForfeitCompensation.NONE, 1, now, owner)),
        )

        val entries = query.get(tournamentId, owner).teams.associateBy { it.teamName }
        assertEquals(WithdrawalReason.DISQUALIFIED, entries.getValue("Owls").withdrawalReason)
        assertNull(entries.getValue("Falcons").withdrawalReason)
    }

    @Test
    fun `a tournament still in setup has no statistics yet`() {
        tournamentRepository.save(tournamentRepository.findById(tournamentId)!!.copy(status = TournamentStatus.SETUP))

        val ex = assertFailsWith<TournamentNotStartedException> { query.get(tournamentId, owner) }
        assertEquals(ErrorCode.TOURNAMENT_NOT_STARTED, ex.code)
    }

    @Test
    fun `a foreign admin cannot read another admin's statistics`() {
        assertFailsWith<NotFoundException> { query.get(tournamentId, AdminUserId("admin-intruder")) }
    }
}
