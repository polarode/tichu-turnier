package turnier.application.usecase

import turnier.testsupport.InMemoryAdminUserRepository
import turnier.domain.AdminUserId
import turnier.domain.Game
import turnier.domain.GameKey
import turnier.domain.ForfeitCompensation
import turnier.domain.Pairing
import turnier.domain.Player
import turnier.domain.PlayerId
import turnier.domain.PlayerResult
import turnier.domain.Round
import turnier.domain.RoundId
import turnier.domain.StandingsEntry
import turnier.domain.Table
import turnier.domain.TableId
import turnier.domain.TableKey
import turnier.domain.Team
import turnier.domain.TeamId
import turnier.domain.TeamResult
import turnier.domain.TeamTotals
import turnier.domain.TichuCall
import turnier.domain.Tournament
import turnier.domain.TournamentId
import turnier.domain.TournamentSettings
import turnier.domain.TournamentStatus
import turnier.domain.Withdrawal
import turnier.domain.WithdrawalReason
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

/**
 * Use-case tests for the admin's standings read: the tournament's teams, rounds,
 * games and confirmations fed into the Standings (GLOSSARY.md), scored with the
 * tournament's own settings, scoped to the owning admin.
 */
class GetStandingsQueryTest {

    private val tournamentId = TournamentId("t-1")
    private val owner = AdminUserId("admin-owner")
    private val now = Instant.parse("2026-01-01T12:00:00Z")

    private val tournamentRepository = InMemoryTournamentRepository()
    private val teamRepository = InMemoryTeamRepository()
    private val roundRepository = InMemoryRoundRepository()
    private val gameRepository = InMemoryGameRepository()
    private val confirmationRepository = InMemoryTableConfirmationRepository()

    private val query = GetStandingsQuery(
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
        // A grand Tichu bonus of 100 shows the tournament's own settings are used.
        tournamentRepository.save(
            Tournament(tournamentId, owner, "Spring Classic", "", 16, TournamentSettings(grandTichuBonus = 100), TournamentStatus.ACTIVE, now, now),
        )
        team("a", "Falcons")
        team("b", "Owls")
        roundRepository.save(
            Round(RoundId("r-1"), tournamentId, 1, Pairing(listOf(Table(TableId(1), listOf(TeamId("a"), TeamId("b")))))),
        )
        // Four games; Falcons call and make a grand Tichu every time: 60 + 100 = 160 vs 40.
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
                    settings = TournamentSettings(grandTichuBonus = 100),
                ),
            )
        }
    }

    private fun confirm(vararg teamIds: String) = teamIds.forEach {
        confirmationRepository.add(TableKey(tournamentId, 1, 1), TeamId(it), now)
    }

    @Test
    fun `a completed table's games are summed with the tournament's settings`() {
        confirm("a", "b")

        assertEquals(
            listOf(
                StandingsEntry(1, TeamTotals(TeamId("a"), "Falcons", 4, 8, 640)),
                StandingsEntry(2, TeamTotals(TeamId("b"), "Owls", 4, 0, 160)),
            ),
            query.get(tournamentId, owner).entries,
        )
    }

    @Test
    fun `a table not yet completed contributes nothing`() {
        confirm("a")

        assertEquals(listOf(0, 0), query.get(tournamentId, owner).entries.map { it.team.gamesPlayed })
    }

    @Test
    fun `a tournament still in setup has no standings yet`() {
        tournamentRepository.save(tournamentRepository.findById(tournamentId)!!.copy(status = TournamentStatus.SETUP))

        val ex = assertFailsWith<TournamentNotStartedException> { query.get(tournamentId, owner) }
        assertEquals(ErrorCode.TOURNAMENT_NOT_STARTED, ex.code)
    }

    @Test
    fun `a foreign admin cannot read another admin's standings`() {
        assertFailsWith<NotFoundException> { query.get(tournamentId, AdminUserId("admin-intruder")) }
    }

    @Test
    fun `a withdrawn team's forfeit games add victory and tichu points to the opponent, not to gamesPlayed`() {
        confirm("a", "b")
        team("c", "Hawks").let { hawks ->
            teamRepository.save(hawks.copy(withdrawal = Withdrawal(WithdrawalReason.VOLUNTARY, ForfeitCompensation.FULL, 2, now, owner)))
        }
        team("d", "Kites")
        roundRepository.save(
            Round(RoundId("r-2"), tournamentId, 2, Pairing(listOf(Table(TableId(2), listOf(TeamId("c"), TeamId("d")))))),
        )
        confirmationRepository.add(TableKey(tournamentId, 2, 2), TeamId("d"), now)

        // Hawks withdrew before playing table 2: its four games are forfeits, 2 VP and 100 TP each for Kites.
        assertEquals(
            listOf(
                StandingsEntry(1, TeamTotals(TeamId("a"), "Falcons", 4, 8, 640)),
                StandingsEntry(2, TeamTotals(TeamId("d"), "Kites", 0, 8, 400)),
                StandingsEntry(3, TeamTotals(TeamId("b"), "Owls", 4, 0, 160)),
                StandingsEntry(4, TeamTotals(TeamId("c"), "Hawks", 0, 0, 0, WithdrawalReason.VOLUNTARY)),
            ),
            query.get(tournamentId, owner).entries,
        )
    }
}
