import type { Participant } from '@/domain/play.domain.ts';
import { seatFromDto } from '@/plays-api/mappers/play.mapper.ts';
import type { NewTichuMatch, TichuMatch, TichuMatchGame } from '@/domain/tichu-match.domain.ts';
import type {
    TichuMatchDto,
    TichuMatchRequestDto,
    TichuMatchSeatRequestDto,
} from '@/tichu-matches-api/dtos/tichu-match.dto.ts';
import { teamFromDto } from '@/tichu-games-api/mappers/tichu-game.mapper.ts';

/** Pure mapping functions. Unit-tested in isolation (see `__tests__`). */

/** Domain input → wire payload: a Player seat sends its id only, a Guest seat its name only. */
export function newTichuMatchToDto(input: NewTichuMatch): TichuMatchRequestDto {
    return {
        target: input.target,
        seats: [
            participantToDto(input.seats[0]),
            participantToDto(input.seats[1]),
            participantToDto(input.seats[2]),
            participantToDto(input.seats[3]),
        ],
    };
}

function participantToDto(participant: Participant): TichuMatchSeatRequestDto {
    return participant.kind === 'player'
        ? { playerId: participant.playerId }
        : { guestName: participant.name };
}

/** Wire response → domain model: the Match's progress with its line-up in seat order and its Games. */
export function tichuMatchFromDto(dto: TichuMatchDto): TichuMatch {
    return {
        playId: dto.playId,
        target: dto.target,
        status: dto.status,
        winningSide: dto.winningSide,
        totals: [dto.totals[0], dto.totals[1]],
        tie: dto.tie,
        startedAt: new Date(dto.startedAt),
        lastActivityAt: new Date(dto.lastActivityAt),
        finishedAt: dto.finishedAt === null ? null : new Date(dto.finishedAt),
        lineUp: dto.lineUp.map(seatFromDto),
        games: dto.games.map(gameFromDto),
    };
}

function gameFromDto(game: TichuMatchDto['games'][number]): TichuMatchGame {
    return {
        number: game.number,
        recordedAt: new Date(game.recordedAt),
        beschiss: game.beschiss,
        doubleWin: game.doubleWin,
        teams: [teamFromDto(game.teams[0]), teamFromDto(game.teams[1])],
    };
}
