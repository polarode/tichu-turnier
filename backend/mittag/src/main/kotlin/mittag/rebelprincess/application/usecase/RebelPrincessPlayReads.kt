package mittag.rebelprincess.application.usecase

import mittag.core.application.api.GuestSeat
import mittag.core.application.api.PlaySeat
import mittag.core.application.api.PlayerSeat
import mittag.core.domain.Circle
import mittag.core.domain.GuestParticipant
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayParticipant
import mittag.core.domain.PlayRepository
import mittag.core.domain.Player
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.PlayerRepository
import mittag.core.vocabulary.NotFoundException
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.application.api.RoundProgress
import mittag.rebelprincess.application.api.RoundSeatProgress
import mittag.rebelprincess.domain.REBEL_PRINCESS_GAME_TYPE
import mittag.rebelprincess.domain.RebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayStatus
import mittag.rebelprincess.domain.asRounds
import mittag.rebelprincess.domain.standings
import mittag.rebelprincess.domain.winners

/*
 * Reading a Rebel Princess Play: finding it for a Circle, and building its progress from its Play and its Rebel Princess part.
 */

/**
 * The Play with [playId] and its Rebel Princess part, read for [circle] with [lookup] (a plain read, or a locked one on the
 * write side). Not found is the same answer for an unknown id, a Play of another Circle or Game Type, and a Play with no
 * Rebel Princess part.
 */
internal fun findRebelPrincessPlay(
    plays: PlayRepository,
    circle: Circle,
    playId: PlayId,
    lookup: (PlayId) -> RebelPrincessPlay?,
): Pair<Play, RebelPrincessPlay> {
    val notFound = NotFoundException("No Rebel Princess Play with id '${playId.value}' in Circle '${circle.slug}'")
    val rebelPrincessPlay = lookup(playId) ?: throw notFound
    val play = plays.find(playId)?.takeIf { it.circleId == circle.id && it.gameType == REBEL_PRINCESS_GAME_TYPE }
        ?: throw notFound
    return play to rebelPrincessPlay
}

/**
 * The progress of a Rebel Princess Play from its Play and its Rebel Princess part: the Rounds oldest first, the standings of
 * the seats that sat in a Round, and the winners once the Play is finished. Every Play seat is listed as a participant.
 */
internal fun rebelPrincessProgress(
    play: Play,
    rebelPrincessPlay: RebelPrincessPlay,
    players: PlayerRepository,
): RebelPrincessPlayProgress {
    val participants = play.participants.sortedBy { it.seat }
    val rounds = rebelPrincessPlay.rounds.sortedBy { it.number }
    val playerIds = participants.filterIsInstance<PlayerParticipant>().map { it.playerId }
    val playersById = players.findByIds(playerIds.toSet()).associateBy { it.id.value }
    val winningParticipants =
        if (rebelPrincessPlay.status == RebelPrincessPlayStatus.FINISHED) winners(rounds.asRounds(participants)) else emptySet()
    return RebelPrincessPlayProgress(
        playId = play.id,
        status = rebelPrincessPlay.status,
        startedAt = play.startedAt,
        lastActivityAt = play.lastActivityAt,
        finishedAt = play.finishedAt,
        participants = participants.map { it.toPlaySeat(playersById) },
        rounds = rounds.map { round ->
            RoundProgress(
                number = round.number,
                card = round.card,
                recordedAt = round.recordedAt,
                beschiss = round.beschiss,
                seats = round.seats.sortedBy { it.playSeat }.map {
                    RoundSeatProgress(seat = it.playSeat, proposals = it.proposals, princess = it.princess)
                },
            )
        },
        totals = standings(rounds),
        winners = participants.filter { it in winningParticipants }.map { it.toPlaySeat(playersById) },
    )
}

/** A participant as the Circle reads it: a Player under the Player's current name, a Guest under its guest name. */
private fun PlayParticipant.toPlaySeat(playersById: Map<String, Player>): PlaySeat = when (this) {
    is PlayerParticipant -> PlayerSeat(
        seat = seat,
        playerId = playerId,
        name = playersById.getValue(playerId.value).name,
    )
    is GuestParticipant -> GuestSeat(seat = seat, guestName = guestName)
}
