package mittag.tichu.infra.rest

import mittag.core.domain.Actor
import mittag.core.vocabulary.InvalidFieldException
import mittag.tichu.application.api.RecordTichuGame
import mittag.tichu.application.api.RecordedTeam
import mittag.tichu.application.api.RecordedTichuGame
import mittag.tichu.application.api.SeatHolder
import tichu.rules.TichuCall
import java.time.Instant

/**
 * Wire body of `POST /api/circles/{slug}/tichu/games`. Every member is nullable so a missing one is answered as a
 * field error by [toCommand], not as an unreadable body; the use case checks the shape and the rules.
 */
data class TichuGameBody(
    val beschiss: Boolean? = null,
    val teams: List<TichuTeamBody?>? = null,
)

data class TichuTeamBody(
    val baseScore: Int? = null,
    val seats: List<TichuSeatBody?>? = null,
)

data class TichuSeatBody(
    val playerId: String? = null,
    val guestName: String? = null,
    val position: Int? = null,
    val call: TichuCall? = null,
    val bombs: Int? = null,
)

/** The stored Game as the Circle receives it: ids and names of the Players, names of the Guests, and the scores. */
data class TichuGameDto(
    val playId: String,
    val startedAt: Instant,
    val beschiss: Boolean,
    val teams: List<TichuTeamDto>,
)

data class TichuTeamDto(
    val baseScore: Int,
    val score: Int,
    val seats: List<TichuSeatDto>,
)

/** One seat: [playerId] and [name] for a Player, [guestName] for a Guest; the other members are null. */
data class TichuSeatDto(
    val playerId: String?,
    val name: String?,
    val guestName: String?,
    val position: Int?,
    val call: TichuCall,
    val bombs: Int,
)

/**
 * Turns the body into the use case's command. A missing value is refused as [InvalidFieldException] on `teams`,
 * because the command takes no nulls; the use case decides the rest.
 */
internal fun TichuGameBody.toCommand(actor: Actor, slug: String): RecordTichuGame.Command =
    RecordTichuGame.Command(
        actor = actor,
        slug = slug,
        beschiss = required(beschiss, "beschiss"),
        teams = required(teams, "teams").map { team ->
            val teamBody = required(team, "a team")
            RecordTichuGame.Team(
                baseScore = required(teamBody.baseScore, "baseScore"),
                seats = required(teamBody.seats, "seats").map { seat ->
                    val seatBody = required(seat, "a seat")
                    RecordTichuGame.Seat(
                        holder = SeatHolder(playerId = seatBody.playerId, guestName = seatBody.guestName),
                        position = seatBody.position,
                        call = required(seatBody.call, "call"),
                        bombs = required(seatBody.bombs, "bombs"),
                    )
                },
            )
        },
    )

private fun <T : Any> required(value: T?, what: String): T =
    value ?: throw InvalidFieldException("teams", "$what is required")

internal fun RecordedTichuGame.toDto() = TichuGameDto(
    playId = playId.value,
    startedAt = startedAt,
    beschiss = beschiss,
    teams = teams.map { it.toDto() },
)

internal fun RecordedTeam.toDto() = TichuTeamDto(
    baseScore = baseScore,
    score = score,
    seats = seats.map { seat ->
        TichuSeatDto(
            playerId = seat.player?.id?.value,
            name = seat.player?.name,
            guestName = seat.guestName,
            position = seat.position,
            call = seat.call,
            bombs = seat.bombs,
        )
    },
)
