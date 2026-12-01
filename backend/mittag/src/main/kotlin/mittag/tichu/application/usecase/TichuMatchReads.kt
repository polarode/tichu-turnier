package mittag.tichu.application.usecase

import mittag.core.application.api.GuestSeat
import mittag.core.application.api.PlaySeat
import mittag.core.application.api.PlayerSeat
import mittag.core.domain.Circle
import mittag.core.domain.GuestParticipant
import mittag.core.domain.Play
import mittag.core.domain.PlayParticipant
import mittag.core.domain.PlayerParticipant
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.Player
import mittag.core.domain.PlayerRepository
import mittag.core.vocabulary.NotFoundException
import mittag.tichu.application.api.MatchGame
import mittag.tichu.application.api.TichuMatchProgress
import mittag.tichu.domain.PlayerOccupant
import mittag.tichu.domain.TICHU_GAME_TYPE
import mittag.tichu.domain.TichuGame
import mittag.tichu.domain.TichuMatch
import mittag.tichu.domain.TichuMatchRepository
import mittag.tichu.domain.matchTotals
import tichu.rules.GameScore

/*
 * Reading a Tichu Match: finding it for a Circle, and building its progress from its Play, Match and Games.
 */

/**
 * The Play with [playId] and its Match, read for [circle]. Not found is the same answer for an unknown id, a Play of
 * another Circle or Game Type, and a Standalone Game, which has no Match. With [forUpdate] the Match's row is locked until
 * the transaction ends (see [TichuMatchRepository.findForUpdate]); the Match is read before the Play, so the Play read is
 * the one after the lock.
 */
internal fun findMatch(
    plays: PlayRepository,
    matches: TichuMatchRepository,
    circle: Circle,
    playId: PlayId,
    forUpdate: Boolean = false,
): Pair<Play, TichuMatch> {
    val notFound = NotFoundException("No Tichu Match with id '${playId.value}' in Circle '${circle.slug}'")
    val match = (if (forUpdate) matches.findForUpdate(playId) else matches.find(playId)) ?: throw notFound
    val play = plays.find(playId)?.takeIf { it.circleId == circle.id && it.gameType == TICHU_GAME_TYPE } ?: throw notFound
    return play to match
}

/**
 * The progress of a Match, from its Play, its Match and its Games in number order: the totals of both Sides over the
 * [scores] of the Games (one per Game, in the same order, see [scoreGames]), the tie flag, the start line-up (the Play's
 * seats 0 to 3) and each Game with its seats named by the Players' current names. One Players lookup covers both.
 */
internal fun matchProgress(
    play: Play,
    match: TichuMatch,
    games: List<TichuGame>,
    players: PlayerRepository,
    scores: List<GameScore> = scoreGames(games),
): TichuMatchProgress {
    val totals = matchTotals(scores)
    val lineUp = play.participants.filter { it.seat in LINE_UP_SEATS }.sortedBy { it.seat }
    val lineUpPlayerIds = lineUp.filterIsInstance<PlayerParticipant>().map { it.playerId }
    val gamePlayerIds = games.flatMap { game -> game.teams.flatMap { team -> team.seats.mapNotNull { (it.occupant as? PlayerOccupant)?.playerId } } }
    val playersById = players.findByIds((lineUpPlayerIds + gamePlayerIds).toSet()).associateBy { it.id.value }
    return TichuMatchProgress(
        playId = play.id,
        target = match.target,
        status = match.status,
        winningSide = match.winningSide,
        totals = totals,
        isTie = match.isTie(totals),
        startedAt = play.startedAt,
        lastActivityAt = play.lastActivityAt,
        finishedAt = play.finishedAt,
        lineUp = lineUp.map { it.toPlaySeat(playersById) },
        games = games.zip(scores) { game, score ->
            MatchGame(
                number = game.number,
                recordedAt = game.recordedAt,
                beschiss = game.beschiss,
                doubleWin = score.doubleWin != null,
                teams = recordedTeams(game.teams, score, playersById),
            )
        },
    )
}

/** The seats of a Match's start line-up: the first four, the Match's own seats. */
private val LINE_UP_SEATS = 0..3

/** A line-up seat as the Circle reads it: a Player under the Player's current name, a Guest under its guest name. */
private fun PlayParticipant.toPlaySeat(playersById: Map<String, Player>): PlaySeat = when (this) {
    is PlayerParticipant -> PlayerSeat(
        seat = seat,
        playerId = playerId,
        name = playersById.getValue(playerId.value).name,
    )
    is GuestParticipant -> GuestSeat(seat = seat, guestName = guestName)
}
