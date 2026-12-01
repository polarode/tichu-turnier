package mittag.tichu.infra.persistence

import mittag.core.domain.PlayId
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuGameId
import mittag.tichu.domain.TichuSeat
import mittag.tichu.domain.TichuTeam
import mittag.tichu.domain.teamOfSeat
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * Persistence model for the row of a [TichuGame], keyed by its own id, numbered within its Play and stamped with the
 * time it was recorded. The two teams'
 * base scores sit in their own columns, team 0 and team 1; the seats are rows of [TichuGameSeatEntity].
 */
@Entity
@Table(name = "tichu_games")
class TichuGameEntity(
    @Id
    val id: String,
    val playId: String,
    val gameNumber: Int,
    val recordedAt: Instant,
    @Column(name = "base_score_0")
    val baseScore0: Int,
    @Column(name = "base_score_1")
    val baseScore1: Int,
    val beschiss: Boolean,
) {
    /** The Game as the domain holds it: each team's seats in seat order, split by [teamOfSeat]. */
    fun toDomain(seats: List<TichuGameSeatEntity>): TichuGame {
        val bySeat = seats.sortedBy { it.seat }.map { it.toDomain() }
        fun seatsOf(team: Int): List<TichuSeat> = bySeat.filter { teamOfSeat(it.seat) == team }
        return TichuGame(
            id = TichuGameId(id),
            playId = PlayId(playId),
            number = gameNumber,
            recordedAt = recordedAt,
            beschiss = beschiss,
            teams = listOf(TichuTeam(baseScore0, seatsOf(0)), TichuTeam(baseScore1, seatsOf(1))),
        )
    }

    companion object {
        fun from(game: TichuGame): TichuGameEntity = TichuGameEntity(
            id = game.id.value,
            playId = game.playId.value,
            gameNumber = game.number,
            recordedAt = game.recordedAt,
            baseScore0 = game.teams[0].baseScore,
            baseScore1 = game.teams[1].baseScore,
            beschiss = game.beschiss,
        )
    }
}
