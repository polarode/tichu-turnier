package mittag.tichu.application.usecase

import mittag.core.domain.Circle
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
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
 * [scores] of the Games (one per Game, in the same order, see [scoreGames]), the tie flag, and each Game with its seats
 * named by the Players' current names.
 */
internal fun matchProgress(
    play: Play,
    match: TichuMatch,
    games: List<TichuGame>,
    players: PlayerRepository,
    scores: List<GameScore> = scoreGames(games),
): TichuMatchProgress {
    val totals = matchTotals(scores)
    val playerIds = games.flatMap { game -> game.teams.flatMap { team -> team.seats.mapNotNull { (it.occupant as? PlayerOccupant)?.playerId } } }
    val playersById = players.findByIds(playerIds.toSet()).associateBy { it.id.value }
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
        games = games.zip(scores) { game, score ->
            MatchGame(
                number = game.number,
                recordedAt = game.recordedAt,
                beschiss = game.beschiss,
                teams = recordedTeams(game.teams, score, playersById),
            )
        },
    )
}
