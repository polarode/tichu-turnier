package mittag.tichu.infra.persistence

import mittag.core.domain.PlayId
import mittag.tichu.domain.MatchStatus
import mittag.tichu.domain.TichuMatch
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table

/**
 * Persistence model for the row of a [TichuMatch], keyed by its Play. The Play's own row sits in the core `plays` table;
 * this row holds the Match's target, status and winning Side (null unless Won).
 */
@Entity
@Table(name = "tichu_matches")
class TichuMatchEntity(
    @Id
    val playId: String,
    val target: Int,
    @Enumerated(EnumType.STRING)
    val status: MatchStatus,
    val winningSide: Int?,
) {
    fun toDomain(): TichuMatch = TichuMatch(
        playId = PlayId(playId),
        target = target,
        status = status,
        winningSide = winningSide,
    )

    companion object {
        fun from(match: TichuMatch): TichuMatchEntity = TichuMatchEntity(
            playId = match.playId.value,
            target = match.target,
            status = match.status,
            winningSide = match.winningSide,
        )
    }
}
