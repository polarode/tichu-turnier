package mittag.tichu.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.application.usecase.resolveLineUp
import mittag.core.domain.CircleRepository
import mittag.core.domain.IdGenerator
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.tichu.application.api.RecordTichuMatchGame
import mittag.tichu.application.api.TichuMatchProgress
import mittag.tichu.domain.MatchStatus
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuGameId
import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.TichuMatchRepository
import mittag.tichu.domain.matchTotals
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Records one Game into a running Tichu Match: checks the Circle and the actor's access, then, under the Match's row lock,
 * that the Play is a Match of that Circle and still running, then the line-up and the Game as a Standalone Game checks
 * them. The lock makes concurrent Games of one Match take turns, so each is numbered after the Games saved before it. The
 * Game is numbered after the Match's Games and stamped now; the Match takes the new totals, which may end it, and the
 * Play's last activity moves to now (its finish too, when the Match is Won). The Play, the Match and the Game are saved in
 * one transaction. Game 1 also sets the Play's seats 0 to 3 to its own line-up (see [firstGameSeats]).
 */
@Transactional
class RecordTichuMatchGameCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val matches: TichuMatchRepository,
    private val games: TichuGameRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) : RecordTichuMatchGame {

    override fun record(command: RecordTichuMatchGame.Command): TichuMatchProgress {
        val circle = policy.circleFor(circles, command.actor, command.slug)
        val (play, match) = findMatch(plays, matches, circle, command.playId, forUpdate = true)
        match.requireRunning()
        requireTeams(command.teams)

        val circlePlayers = players.findByCircle(circle.id).associateBy { it.id.value }
        val lineUp = resolveLineUp(seatHoldersOf(command.teams), circlePlayers, play.participants)
        val teams = buildTeams(command.teams, lineUp.occupants)

        val now = clock.storedNow()
        val earlier = games.findByPlayIds(listOf(play.id))
        val game = TichuGame(
            id = TichuGameId(idGenerator.newId()),
            playId = play.id,
            number = earlier.size + 1,
            recordedAt = now,
            beschiss = command.beschiss,
            teams = teams,
        )
        val allGames = earlier + game
        // Each Game is scored once: a broken rule of the new Game is refused here, before anything is saved.
        val scores = scoreGames(allGames)
        val updatedMatch = match.afterGame(matchTotals(scores))
        val updatedPlay = play.copy(
            lastActivityAt = now,
            finishedAt = if (updatedMatch.status == MatchStatus.WON) now else play.finishedAt,
            // Game 1 makes seats 0 to 3 its own line-up: a start-line-up person who did not play leaves the Play. The
            // save overwrites those four seats, so nobody else stays. Later Games add their new people from seat 4 on.
            participants = if (earlier.isEmpty()) firstGameSeats(lineUp.occupants) else play.participants + lineUp.joined,
        )

        plays.save(updatedPlay)
        matches.save(updatedMatch)
        games.save(game)
        return matchProgress(updatedPlay, updatedMatch, allGames, players, scores)
    }
}
