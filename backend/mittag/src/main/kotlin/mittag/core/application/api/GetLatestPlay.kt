package mittag.core.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId
import mittag.core.domain.PlayerId
import java.time.Instant

/**
 * Inbound port: the latest Play of [gameType] in the Circle with [slug], or null when the Circle has none of that
 * type (glossary: Play, Game Type). A missing, blank or unregistered game type is refused as invalid on the field
 * `gameType`. Allowed for a Shared Login of that Circle, the Owner and its Circle Admins; anyone else is forbidden.
 */
interface GetLatestPlay {

    fun latest(actor: Actor, slug: String, gameType: String?): LatestPlay?
}

/** The latest Play of a Game Type: its id, start time and seats in seat order. */
data class LatestPlay(
    val playId: PlayId,
    val startedAt: Instant,
    val participants: List<LatestPlayParticipant>,
)

/**
 * One seat of a [LatestPlay]: a [LatestPlayer] with that Player's current name, or a [LatestGuest] with its name.
 * The seat's Player row always exists: play_participants.player_id is ON DELETE RESTRICT, so a seated Player that
 * cannot be read is an invariant breach, and the use case fails rather than answering a null name.
 */
sealed interface LatestPlayParticipant {
    val seat: Int
}

/** A seat held by a Player of the Circle, under the Player's current [name]. */
data class LatestPlayer(
    override val seat: Int,
    val playerId: PlayerId,
    val name: String,
) : LatestPlayParticipant

/** A seat held by a Guest, under its normalized [guestName]. */
data class LatestGuest(
    override val seat: Int,
    val guestName: String,
) : LatestPlayParticipant
