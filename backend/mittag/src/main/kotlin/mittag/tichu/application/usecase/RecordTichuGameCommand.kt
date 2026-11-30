package mittag.tichu.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.application.usecase.PlayerNameValidator
import mittag.core.domain.CircleRepository
import mittag.core.domain.GuestParticipant
import mittag.core.domain.IdGenerator
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayParticipant
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerId
import mittag.core.domain.Player
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.PlayerRepository
import mittag.core.domain.normalizePlayerName
import mittag.core.domain.playerNameKey
import mittag.core.vocabulary.InvalidFieldException
import mittag.core.vocabulary.InvalidLineUpException
import mittag.core.vocabulary.NotFoundException
import mittag.tichu.application.api.RecordTichuGame
import mittag.tichu.application.api.RecordedSeat
import mittag.tichu.application.api.RecordedTeam
import mittag.tichu.application.api.RecordedTichuGame
import mittag.tichu.domain.TICHU_GAME_TYPE
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.TichuSeat
import mittag.tichu.domain.TichuTeam
import mittag.tichu.vocabulary.GameInvalidException
import org.springframework.transaction.annotation.Transactional
import tichu.rules.GameFacts
import tichu.rules.GameScore
import tichu.rules.PlayerFacts
import tichu.rules.RuleViolation
import tichu.rules.TeamFacts
import tichu.rules.TichuCall
import tichu.rules.TichuRuleViolation
import tichu.rules.score
import java.time.Clock
import java.time.temporal.ChronoUnit

/**
 * Records a Standalone Tichu Game: checks the Circle and the actor's access, then the shape of the input, then
 * the line-up's seat rules, then scores it with tichu-core. The Play and the Game are saved in one transaction.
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
        val circle = circles.findBySlug(command.slug)
            ?: throw NotFoundException("No Circle with slug '${command.slug}'")
        policy.require(command.actor, circle)
        requireShape(command.teams)

        val circlePlayers = players.findByCircle(circle.id).associateBy { it.id.value }
        val seats = command.teams.flatMap { it.seats }
        val participants = lineUp(seats, circlePlayers)
        val score = scoreGame(command)

        // Each seat's number, position and call are built once and feed both the stored Game and the response.
        val tichuTeams = command.teams.mapIndexed { teamIndex, team ->
            TichuTeam(
                baseScore = team.baseScore,
                seats = team.seats.mapIndexed { seatIndex, seat ->
                    TichuSeat(seatNumber(teamIndex, seatIndex), seat.position, seat.call, seat.bombs)
                },
            )
        }
        val gameScores = listOf(score.first, score.second).map { it.gameScore }

        // Postgres stores microseconds; truncating here keeps the answer's startedAt equal to the stored one.
        val startedAt = clock.instant().truncatedTo(ChronoUnit.MICROS)
        val play = plays.save(Play(PlayId(idGenerator.newId()), circle.id, TICHU_GAME_TYPE, startedAt, participants))
        games.save(TichuGame(playId = play.id, beschiss = command.beschiss, teams = tichuTeams))

        return RecordedTichuGame(
            playId = play.id,
            startedAt = startedAt,
            beschiss = command.beschiss,
            teams = tichuTeams.mapIndexed { teamIndex, team ->
                RecordedTeam(
                    baseScore = team.baseScore,
                    score = gameScores[teamIndex],
                    seats = team.seats.map { seat ->
                        val participant = participants[seat.seat]
                        RecordedSeat(
                            seat = seat.seat,
                            player = (participant as? PlayerParticipant)?.let { circlePlayers.getValue(it.playerId.value) },
                            guestName = (participant as? GuestParticipant)?.guestName,
                            position = seat.position,
                            call = seat.call,
                            bombs = seat.bombs,
                        )
                    },
                )
            },
        )
    }

    /** Seats 0 and 1 are the first team, 2 and 3 the second. */
    private fun seatNumber(teamIndex: Int, seatIndex: Int): Int = 2 * teamIndex + seatIndex

    /** Two teams of two seats, each seat naming exactly one Player id or one Guest name. */
    private fun requireShape(teams: List<RecordTichuGame.Team>) {
        if (teams.size != 2 || teams.any { it.seats.size != 2 }) {
            throw InvalidFieldException(
                "teams",
                "A Tichu Game needs exactly 2 teams of 2 seats, got ${teams.size} teams",
            )
        }
        if (teams.any { team -> team.seats.any { (it.playerId == null) == (it.guestName == null) } }) {
            throw InvalidFieldException("teams", "Each seat holds exactly one Player or one Guest")
        }
    }

    /**
     * The participants in seat order, after the seat rules: a Player sits once and belongs to the Circle; a
     * Guest's name is normalized, not blank or over-long, not shared with another Guest, and not named like a
     * Player of the Circle.
     */
    private fun lineUp(seats: List<RecordTichuGame.Seat>, circlePlayers: Map<String, Player>): List<PlayParticipant> {
        val seated = mutableSetOf<String>()
        val guestKeys = mutableSetOf<String>()
        val playerKeys = circlePlayers.values.map { playerNameKey(it.name) }.toSet()
        return seats.mapIndexed { index, seat ->
            val playerId = seat.playerId
            if (playerId != null) {
                if (playerId !in circlePlayers) {
                    throw InvalidLineUpException("Player '$playerId' is not in this Circle")
                }
                if (!seated.add(playerId)) {
                    throw InvalidLineUpException("A Player may sit in only one seat")
                }
                PlayerParticipant(index, PlayerId(playerId))
            } else {
                val name = normalizePlayerName(requireNotNull(seat.guestName))
                if (name.isEmpty()) {
                    throw InvalidLineUpException("Guest name must not be blank")
                }
                if (name.length > PlayerNameValidator.MAX_LENGTH) {
                    throw InvalidLineUpException("Guest name must be at most ${PlayerNameValidator.MAX_LENGTH} characters")
                }
                val key = playerNameKey(name)
                if (!guestKeys.add(key)) {
                    throw InvalidLineUpException("Two Guests may not share the name '$name'")
                }
                if (key in playerKeys) {
                    throw InvalidLineUpException("A Guest may not be named like a Player of this Circle")
                }
                GuestParticipant(index, name)
            }
        }
    }

    /** Scores the two teams with tichu-core; a broken rule becomes a [GameInvalidException] on its field. */
    private fun scoreGame(command: RecordTichuGame.Command): GameScore {
        val (first, second) = command.teams.map { team ->
            TeamFacts(team.baseScore, team.seats[0].facts(), team.seats[1].facts())
        }
        return try {
            score(GameFacts(first = first, second = second, beschiss = command.beschiss))
        } catch (violation: TichuRuleViolation) {
            throw violation.toGameInvalid()
        }
    }

    private fun RecordTichuGame.Seat.facts(): PlayerFacts = PlayerFacts(position, call, bombs)

    /** Maps a tichu-core rule violation to the field the frontend highlights, as turnier does. */
    private fun TichuRuleViolation.toGameInvalid(): GameInvalidException {
        val field = when (reason) {
            RuleViolation.DOUBLE_WIN_BASE_SCORE, RuleViolation.BASE_SCORE_SUM -> "baseScore"
            RuleViolation.DOUBLE_WIN_POSITIONS, RuleViolation.POSITIONS -> "position"
            RuleViolation.BOMBS -> "bombs"
        }
        return GameInvalidException(field, message.orEmpty())
    }
}
