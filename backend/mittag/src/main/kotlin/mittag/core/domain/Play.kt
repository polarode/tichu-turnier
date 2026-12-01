package mittag.core.domain

import java.time.Instant

/**
 * One recorded game of any Game Type in a Circle, with who took part and when (glossary: Play). It is the
 * core index row of ADR 0003: a Game Type's own record points to it by [id]. [participants] are in seat
 * order, seats 0 to n-1, and each Game Type says what its [gameType] id means.
 */
data class Play(
    val id: PlayId,
    val circleId: CircleId,
    val gameType: String,
    val startedAt: Instant,
    /** When the Play last gained content; a Game Type bumps it. Equal to [startedAt] until it does. */
    val lastActivityAt: Instant,
    /** When the Play was finished, null while it is in progress (ADR 0005). */
    val finishedAt: Instant?,
    val participants: List<PlayParticipant>,
)

/** A typed id keeps domain signatures explicit and avoids passing bare strings around. */
@JvmInline
value class PlayId(val value: String)

/** Who sat in one seat of a [Play]: exactly one Player or one Guest (glossary: Player, Guest). */
sealed interface PlayParticipant {
    val seat: Int
}

/** A seat held by a Player of the Circle. */
data class PlayerParticipant(override val seat: Int, val playerId: PlayerId) : PlayParticipant

/** A seat held by a Guest, under its normalized name, for this Play only. */
data class GuestParticipant(override val seat: Int, val guestName: String) : PlayParticipant
