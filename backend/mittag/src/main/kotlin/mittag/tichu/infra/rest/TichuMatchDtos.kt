package mittag.tichu.infra.rest

import mittag.core.domain.Actor
import mittag.core.domain.PlayId
import mittag.core.infra.rest.PlaySeatDto
import mittag.core.infra.rest.toDto
import mittag.core.vocabulary.InvalidFieldException
import mittag.tichu.application.api.CreateTichuMatch
import mittag.tichu.application.api.MatchGame
import mittag.tichu.application.api.RecordTichuMatchGame
import mittag.tichu.application.api.SeatHolder
import mittag.tichu.application.api.TichuMatchProgress
import mittag.tichu.domain.MatchStatus
import java.time.Instant

/**
 * Wire body of `POST /api/circles/{slug}/tichu/matches`. Every member is nullable so a missing one is answered as a
 * field error by [toCreateCommand], not as an unreadable body; the use case checks the target and the line-up.
 */
data class TichuMatchBody(
    val target: Int? = null,
    val seats: List<TichuMatchSeatBody?>? = null,
)

data class TichuMatchSeatBody(
    val playerId: String? = null,
    val guestName: String? = null,
)

/**
 * The progress of a Match as the Circle receives it: its target, status, winning side, per-Side totals (side 0 and
 * side 1), the tie flag, the Play's times, the start [lineUp] (seats 0 to 3, in seat order, the wire shape of
 * `/plays/latest` participants) and each Game with its teams as a Standalone Game shows them.
 */
data class TichuMatchDto(
    val playId: String,
    val target: Int,
    val status: MatchStatus,
    val winningSide: Int?,
    val totals: List<Int>,
    val tie: Boolean,
    val startedAt: Instant,
    val lastActivityAt: Instant,
    val finishedAt: Instant?,
    val lineUp: List<PlaySeatDto>,
    val games: List<TichuMatchGameDto>,
)

data class TichuMatchGameDto(
    val number: Int,
    val recordedAt: Instant,
    val beschiss: Boolean,
    val doubleWin: Boolean,
    val teams: List<TichuTeamDto>,
)

/** Turns the body into the use case's command; a missing value is refused as [InvalidFieldException] on its field. */
internal fun TichuMatchBody.toCreateCommand(actor: Actor, slug: String): CreateTichuMatch.Command =
    CreateTichuMatch.Command(
        actor = actor,
        slug = slug,
        target = requiredOn(target, "target"),
        seats = requiredOn(seats, "seats").map { seat ->
            val seatBody = requiredOn(seat, "seats")
            SeatHolder(playerId = seatBody.playerId, guestName = seatBody.guestName)
        },
    )

/** The body of a Game recorded into a Match is the Standalone Game's body; this reads it into the Match's command. */
internal fun TichuGameBody.toMatchCommand(actor: Actor, slug: String, playId: PlayId): RecordTichuMatchGame.Command {
    val game = toCommand(actor, slug)
    return RecordTichuMatchGame.Command(
        actor = actor,
        slug = slug,
        playId = playId,
        beschiss = game.beschiss,
        teams = game.teams,
    )
}

internal fun TichuMatchProgress.toDto() = TichuMatchDto(
    playId = playId.value,
    target = target,
    status = status,
    winningSide = winningSide,
    totals = listOf(totals.side0, totals.side1),
    tie = isTie,
    startedAt = startedAt,
    lastActivityAt = lastActivityAt,
    finishedAt = finishedAt,
    lineUp = lineUp.map { it.toDto() },
    games = games.map { it.toDto() },
)

private fun MatchGame.toDto() = TichuMatchGameDto(
    number = number,
    recordedAt = recordedAt,
    beschiss = beschiss,
    doubleWin = doubleWin,
    teams = teams.map { it.toDto() },
)

private fun <T : Any> requiredOn(value: T?, field: String): T =
    value ?: throw InvalidFieldException(field, "$field is required")
