package mittag.tichu.application.usecase

import mittag.core.application.api.SeatHolder
import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.application.usecase.requireOneHolderEach
import mittag.core.application.usecase.resolveLineUp
import mittag.core.domain.CircleRepository
import mittag.core.domain.IdGenerator
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.core.vocabulary.InvalidFieldException
import mittag.tichu.application.api.CreateTichuMatch
import mittag.tichu.application.api.TichuMatchProgress
import mittag.tichu.domain.MatchStatus
import mittag.tichu.domain.TICHU_GAME_TYPE
import mittag.tichu.domain.TichuMatch
import mittag.tichu.domain.TichuMatchRepository
import mittag.tichu.domain.isValidTarget
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Creates a Tichu Match: checks the Circle and the actor's access, then the target, then the four seats' line-up with
 * the rules of a Standalone Game. The Play, starting and last active now, and the running Match are saved in one
 * transaction. The Play's participants are the four seats, in seat order.
 */
@Transactional
class CreateTichuMatchCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val matches: TichuMatchRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) : CreateTichuMatch {

    override fun create(command: CreateTichuMatch.Command): TichuMatchProgress {
        val circle = policy.circleFor(circles, command.actor, command.slug)
        if (!isValidTarget(command.target)) {
            throw InvalidFieldException(
                "target",
                "A Match target is a multiple of 50 from 100 to 10000, got ${command.target}",
            )
        }
        requireFourSeats(command.seats)

        val circlePlayers = players.findByCircle(circle.id).associateBy { it.id.value }
        val lineUp = resolveLineUp(command.seats, circlePlayers, participants = emptyList())

        val now = clock.storedNow()
        val play = plays.save(
            Play(
                id = PlayId(idGenerator.newId()),
                circleId = circle.id,
                gameType = TICHU_GAME_TYPE,
                startedAt = now,
                lastActivityAt = now,
                finishedAt = null,
                participants = lineUp.joined,
            ),
        )
        val match = matches.save(TichuMatch(play.id, command.target, MatchStatus.RUNNING, winningSide = null))
        return matchProgress(play, match, games = emptyList(), players = players)
    }

    /** Four seats, each naming exactly one Player or one Guest. */
    private fun requireFourSeats(seats: List<SeatHolder>) {
        if (seats.size != 4) {
            throw InvalidFieldException("seats", "A Tichu Match needs exactly 4 seats, got ${seats.size}")
        }
        requireOneHolderEach(seats, field = "seats")
    }
}
