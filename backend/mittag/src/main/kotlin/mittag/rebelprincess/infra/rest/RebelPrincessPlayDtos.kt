package mittag.rebelprincess.infra.rest

import mittag.core.application.api.SeatHolder
import mittag.core.domain.Actor
import mittag.core.domain.PlayId
import mittag.core.infra.rest.PlaySeatDto
import mittag.core.infra.rest.toDto
import mittag.core.vocabulary.InvalidFieldException
import mittag.rebelprincess.application.api.CorrectRebelPrincessRound
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.application.api.RecordRebelPrincessRound
import mittag.rebelprincess.application.api.RoundProgress
import mittag.rebelprincess.application.api.RoundSeatProgress
import mittag.rebelprincess.application.api.StartRebelPrincessPlay
import mittag.rebelprincess.domain.Princess
import mittag.rebelprincess.domain.RebelPrincessPlayStatus
import mittag.rebelprincess.domain.RoundCard
import mittag.rebelprincess.domain.Standing
import java.time.Instant

/**
 * Wire body of `POST /api/circles/{slug}/rebel-princess/plays`. Every member is nullable so a missing one is answered as a
 * field error by [toCommand], not as an unreadable body; the use case checks the seat count and the line-up.
 */
data class RebelPrincessPlayBody(
    val seats: List<RebelPrincessSeatBody?>? = null,
)

data class RebelPrincessSeatBody(
    val playerId: String? = null,
    val guestName: String? = null,
)

/**
 * Wire body of `POST /api/circles/{slug}/rebel-princess/plays/{id}/rounds`. Every member is nullable so a missing one is
 * answered as a field error by [toCommand]; the card and the Princesses are enum names, so an unknown one is an unreadable
 * body. A missing [beschiss] reads as a Round that was not flagged, so a client deployed before the flag keeps working.
 */
data class RebelPrincessRoundBody(
    val card: RoundCard? = null,
    val beschiss: Boolean? = null,
    val seats: List<RebelPrincessRoundSeatBody?>? = null,
)

data class RebelPrincessRoundSeatBody(
    val playerId: String? = null,
    val guestName: String? = null,
    val proposals: Int? = null,
    val princess: Princess? = null,
)

/**
 * The progress of a Rebel Princess Play as the Circle receives it: its status, the Play's times, the participants in seat
 * order (the wire shape of `/plays/latest` participants), each participant's total and average, and the winners.
 */
data class RebelPrincessPlayDto(
    val playId: String,
    val status: RebelPrincessPlayStatus,
    val startedAt: Instant,
    val lastActivityAt: Instant,
    val finishedAt: Instant?,
    val participants: List<PlaySeatDto>,
    val rounds: List<RebelPrincessRoundDto>,
    val totals: List<ParticipantTotalDto>,
    val winners: List<PlaySeatDto>,
)

/** One Round, oldest first in the list: its number (1 up), card, recording time, Beschiss mark and seats in seat order. */
data class RebelPrincessRoundDto(
    val number: Int,
    val card: RoundCard,
    val recordedAt: Instant,
    val beschiss: Boolean,
    val seats: List<RebelPrincessRoundSeatDto>,
)

data class RebelPrincessRoundSeatDto(
    val seat: Int,
    val proposals: Int,
    val princess: Princess?,
)

data class ParticipantTotalDto(
    val seat: Int,
    val total: Int,
    val average: Double?,
    val roundsPlayed: Int,
)

/** Turns the body into the use case's command; a missing value is refused as [InvalidFieldException] on `seats`. */
internal fun RebelPrincessPlayBody.toCommand(actor: Actor, slug: String): StartRebelPrincessPlay.Command =
    StartRebelPrincessPlay.Command(
        actor = actor,
        slug = slug,
        seats = requiredOn(seats, "seats").map { seat ->
            val seatBody = requiredOn(seat, "seats")
            SeatHolder(playerId = seatBody.playerId, guestName = seatBody.guestName)
        },
    )

/** Turns the body into the record command; a missing value is refused as [InvalidFieldException] on its field. */
internal fun RebelPrincessRoundBody.toCommand(actor: Actor, slug: String, playId: PlayId): RecordRebelPrincessRound.Command =
    RecordRebelPrincessRound.Command(
        actor = actor,
        slug = slug,
        playId = playId,
        card = requiredOn(card, "card"),
        beschiss = beschiss ?: false,
        seats = toSeats(),
    )

/**
 * Turns the body into the correct command for the Round numbered [number]; the body is the record body. A body that names no
 * Beschiss mark passes null on, so the Round keeps the mark it carries.
 */
internal fun RebelPrincessRoundBody.toCorrectCommand(
    actor: Actor,
    slug: String,
    playId: PlayId,
    number: Int,
): CorrectRebelPrincessRound.Command = CorrectRebelPrincessRound.Command(
    actor = actor,
    slug = slug,
    playId = playId,
    number = number,
    card = requiredOn(card, "card"),
    beschiss = beschiss,
    seats = toSeats(),
)

private fun RebelPrincessRoundBody.toSeats(): List<RecordRebelPrincessRound.Seat> =
    requiredOn(seats, "seats").map { seat ->
        val seatBody = requiredOn(seat, "seats")
        RecordRebelPrincessRound.Seat(
            holder = SeatHolder(playerId = seatBody.playerId, guestName = seatBody.guestName),
            proposals = requiredOn(seatBody.proposals, "proposals"),
            princess = seatBody.princess,
        )
    }

internal fun RebelPrincessPlayProgress.toDto() = RebelPrincessPlayDto(
    playId = playId.value,
    status = status,
    startedAt = startedAt,
    lastActivityAt = lastActivityAt,
    finishedAt = finishedAt,
    participants = participants.map { it.toDto() },
    rounds = rounds.map { it.toDto() },
    totals = totals.map { it.toDto() },
    winners = winners.map { it.toDto() },
)

private fun RoundProgress.toDto() = RebelPrincessRoundDto(
    number = number,
    card = card,
    recordedAt = recordedAt,
    beschiss = beschiss,
    seats = seats.map { it.toDto() },
)

private fun RoundSeatProgress.toDto() = RebelPrincessRoundSeatDto(seat = seat, proposals = proposals, princess = princess)

private fun Standing.toDto() =
    ParticipantTotalDto(seat = seat, total = total, average = average, roundsPlayed = roundsPlayed)

private fun <T : Any> requiredOn(value: T?, field: String): T =
    value ?: throw InvalidFieldException(field, "$field is required")
