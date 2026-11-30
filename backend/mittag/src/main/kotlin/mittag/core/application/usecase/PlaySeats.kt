package mittag.core.application.usecase

import mittag.core.application.api.GuestSeat
import mittag.core.application.api.PlayerSeat
import mittag.core.application.api.PlaySeat
import mittag.core.domain.GuestParticipant
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.PlayerRepository

/**
 * The seats of every Play in [plays], in seat order, each Player seat named by the Player's current name. The Players
 * are read in one batch for all the Plays.
 */
internal fun seatsOf(plays: Collection<Play>, players: PlayerRepository): Map<PlayId, List<PlaySeat>> {
    val playerIds = plays.flatMap { play -> play.participants.filterIsInstance<PlayerParticipant>().map { it.playerId } }
    val namesById = players.findByIds(playerIds.toSet()).associate { it.id to it.name }
    return plays.associate { play ->
        play.id to play.participants.sortedBy { it.seat }.map { participant ->
            when (participant) {
                is PlayerParticipant -> PlayerSeat(
                    seat = participant.seat,
                    playerId = participant.playerId,
                    name = namesById[participant.playerId]
                        ?: error("Play ${play.id.value} seats Player ${participant.playerId.value}, which does not exist"),
                )
                is GuestParticipant -> GuestSeat(seat = participant.seat, guestName = participant.guestName)
            }
        }
    }
}
