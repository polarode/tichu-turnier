package mittag.tichu.infra.persistence

import mittag.tichu.domain.TichuGame
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

/**
 * Persistence model for the row of a [TichuGame], keyed by its Play. The two teams' base scores sit in their own
 * columns, team 0 and team 1; the seats are rows of [TichuGameSeatEntity].
 */
@Entity
@Table(name = "tichu_games")
class TichuGameEntity(
    @Id
    val playId: String,
    @Column(name = "base_score_0")
    val baseScore0: Int,
    @Column(name = "base_score_1")
    val baseScore1: Int,
    val beschiss: Boolean,
) {
    companion object {
        fun from(game: TichuGame): TichuGameEntity = TichuGameEntity(
            playId = game.playId.value,
            baseScore0 = game.teams[0].baseScore,
            baseScore1 = game.teams[1].baseScore,
            beschiss = game.beschiss,
        )
    }
}
