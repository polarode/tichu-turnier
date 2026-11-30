package mittag.core.application.usecase

import mittag.core.application.api.GetLatestPlay
import mittag.core.application.api.LatestGuest
import mittag.core.application.api.LatestPlay
import mittag.core.application.api.LatestPlayer
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.GuestParticipant
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.PlayerRepository
import mittag.core.vocabulary.NotFoundException

/**
 * The latest Play of a registered Game Type in one Circle, with each seat's current Player name. Access is checked by
 * [CircleAccessPolicy] before the game type is resolved, as in ListPlayers.
 */
class GetLatestPlayCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val gameTypes: GameTypes,
    private val plays: PlayRepository,
    private val players: PlayerRepository,
) : GetLatestPlay {

    override fun latest(actor: Actor, slug: String, gameType: String?): LatestPlay? {
        val circle = circles.findBySlug(slug)
            ?: throw NotFoundException("No Circle with slug '$slug'")
        policy.require(actor, circle)
        val type = gameTypes.resolve(gameType)
        val play = plays.findLatest(circle.id, type) ?: return null

        val playerIds = play.participants.filterIsInstance<PlayerParticipant>().map { it.playerId }
        val namesById = players.findByIds(playerIds.toSet()).associate { it.id to it.name }
        val seats = play.participants.sortedBy { it.seat }.map { participant ->
            when (participant) {
                is PlayerParticipant -> LatestPlayer(
                    seat = participant.seat,
                    playerId = participant.playerId,
                    name = namesById[participant.playerId]
                        ?: error("Seat ${participant.seat} of play ${play.id.value} seats a Player that does not exist"),
                )
                is GuestParticipant -> LatestGuest(seat = participant.seat, guestName = participant.guestName)
            }
        }
        return LatestPlay(playId = play.id, startedAt = play.startedAt, participants = seats)
    }
}
