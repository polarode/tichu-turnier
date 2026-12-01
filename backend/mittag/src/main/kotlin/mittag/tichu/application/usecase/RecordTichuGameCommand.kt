package mittag.tichu.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.application.usecase.resolveLineUp
import mittag.core.domain.CircleRepository
import mittag.core.domain.IdGenerator
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.tichu.application.api.RecordTichuGame
import mittag.tichu.application.api.RecordedTichuGame
import mittag.tichu.domain.TICHU_GAME_TYPE
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuGameId
import mittag.tichu.domain.TichuGameRepository
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Records a Standalone Tichu Game: checks the Circle and the actor's access, then the shape of the input, then
 * the line-up's seat rules, then scores it with tichu-core. The Play and the Game are saved in one transaction.
 * The line-up, scoring and result shape are shared with the Tichu Match use cases (see TichuLineUps.kt, TichuScoring.kt).
 */
@Transactional
class RecordTichuGameCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val games: TichuGameRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) : RecordTichuGame {

    override fun record(command: RecordTichuGame.Command): RecordedTichuGame {
        val circle = policy.circleFor(circles, command.actor, command.slug)
        requireTeams(command.teams)

        val circlePlayers = players.findByCircle(circle.id).associateBy { it.id.value }
        val lineUp = resolveLineUp(seatHoldersOf(command.teams), circlePlayers, participants = emptyList())
        val tichuTeams = buildTeams(command.teams, lineUp.occupants)
        val score = scoreTichuGame(command.beschiss, tichuTeams)

        val startedAt = clock.storedNow()
        // A Standalone Game is finished when it is recorded, so its Play is finished at once.
        val play = plays.save(
            Play(
                id = PlayId(idGenerator.newId()),
                circleId = circle.id,
                gameType = TICHU_GAME_TYPE,
                startedAt = startedAt,
                lastActivityAt = startedAt,
                finishedAt = startedAt,
                participants = lineUp.joined,
            ),
        )
        games.save(
            TichuGame(
                id = TichuGameId(idGenerator.newId()),
                playId = play.id,
                number = 1,
                recordedAt = startedAt,
                beschiss = command.beschiss,
                teams = tichuTeams,
            ),
        )

        return RecordedTichuGame(
            playId = play.id,
            startedAt = startedAt,
            beschiss = command.beschiss,
            teams = recordedTeams(tichuTeams, score, circlePlayers),
        )
    }
}
