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
import mittag.core.vocabulary.InvalidFieldException
import mittag.core.vocabulary.NotFoundException
import mittag.rebelprincess.application.api.ParticipantTotal
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.application.api.RoundProgress
import mittag.rebelprincess.application.api.RoundSeatProgress
import mittag.rebelprincess.domain.REBEL_PRINCESS_GAME_TYPE
import mittag.rebelprincess.domain.RebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import mittag.rebelprincess.domain.RebelPrincessPlayStatus
import mittag.rebelprincess.domain.RecordedRound
import mittag.rebelprincess.domain.Round
import mittag.rebelprincess.domain.asRounds
import mittag.rebelprincess.domain.winners

/*
 * Reading a Rebel Princess Play: finding it for a Circle, and building its progress from its Play and its record.
 */

/** A Rebel Princess Play has three to six seats, one holder each. */
internal fun requireSeatCount(count: Int) {
    if (count !in 3..6) {
        throw InvalidFieldException("seats", "A Rebel Princess Play needs 3 to 6 seats, got $count")
    }
}

/** The Round numbered [number] of this Play, or not found when the Play has no Round with that number. */
internal fun RebelPrincessPlay.roundOrNotFound(number: Int): RecordedRound =
    roundNumbered(number) ?: throw NotFoundException("No Round $number in Rebel Princess Play '${playId.value}'")

/**
 * The Play with [playId] and its Rebel Princess record, read for [circle]. Not found is the same answer for an unknown id,
 * a Play of another Circle or Game Type, and a Play with no Rebel Princess record. With [forUpdate] the record's row is locked
 * until the transaction ends (see [RebelPrincessPlayRepository.findForUpdate]).
 */
internal fun findRebelPrincessPlay(
    plays: PlayRepository,
    rebelPrincessPlays: RebelPrincessPlayRepository,
    circle: Circle,
    playId: PlayId,
    forUpdate: Boolean = false,
): Pair<Play, RebelPrincessPlay> {
    val notFound = NotFoundException("No Rebel Princess Play with id '${playId.value}' in Circle '${circle.slug}'")
    val rebelPrincessPlay = (if (forUpdate) rebelPrincessPlays.findForUpdate(playId) else rebelPrincessPlays.find(playId))
        ?: throw notFound
    val play = plays.find(playId)?.takeIf { it.circleId == circle.id && it.gameType == REBEL_PRINCESS_GAME_TYPE }
        ?: throw notFound
    return play to rebelPrincessPlay
}

/**
 * The progress of a Rebel Princess Play from its Play and its record: the Rounds oldest first, each participant's total,
 * average and Rounds played over them, and the winners once the Play is finished.
 */
internal fun rebelPrincessProgress(
    play: Play,
    rebelPrincessPlay: RebelPrincessPlay,
    players: PlayerRepository,
): RebelPrincessPlayProgress {
    val participants = play.participants.sortedBy { it.seat }
    val rounds = rebelPrincessPlay.rounds.sortedBy { it.number }
    val domainRounds = rounds.asRounds(participants)
    val playerIds = participants.filterIsInstance<PlayerParticipant>().map { it.playerId }
    val playersById = players.findByIds(playerIds.toSet()).associateBy { it.id.value }
    val winningParticipants =
        if (rebelPrincessPlay.status == RebelPrincessPlayStatus.FINISHED) winners(domainRounds) else emptySet()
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
                seats = round.seats.sortedBy { it.playSeat }.map {
                    RoundSeatProgress(seat = it.playSeat, proposals = it.proposals, princess = it.princess)
                },
            )
        },
        totals = participants.map { it.totalIn(domainRounds) },
        winners = participants.filter { it in winningParticipants }.map { it.toPlaySeat(playersById) },
    )
}

/** The Proposals of this participant summed over the [rounds] it sat in, with their average and how many Rounds that was. */
private fun PlayParticipant.totalIn(rounds: List<Round>): ParticipantTotal {
    val proposals = rounds.mapNotNull { it.proposals[this] }
    val total = proposals.sum()
    return ParticipantTotal(
        seat = seat,
        total = total,
        average = if (proposals.isEmpty()) null else total.toDouble() / proposals.size,
        roundsPlayed = proposals.size,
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
