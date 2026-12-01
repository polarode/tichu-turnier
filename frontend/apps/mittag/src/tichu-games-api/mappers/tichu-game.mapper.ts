import type { Participant } from '@/domain/play.domain.ts';
import type {
    TichuGame,
    TichuGameInput,
    TichuGameSeat,
    TichuGameTeam,
    TichuSeatInput,
    TichuTeamInput,
} from '@/domain/tichu-game.domain.ts';
import type {
    TichuGameDto,
    TichuGameRequestDto,
    TichuSeatRequestDto,
} from '@/tichu-games-api/dtos/tichu-game.dto.ts';

/** Pure mapping functions. Unit-tested in isolation (see `__tests__`). */

/** Domain input → wire payload: a Player seat sends its id only, a Guest seat its name only. */
export function tichuGameInputToDto(input: TichuGameInput): TichuGameRequestDto {
    return {
        beschiss: input.beschiss,
        teams: [teamInputToDto(input.teams[0]), teamInputToDto(input.teams[1])],
    };
}

function teamInputToDto(team: TichuTeamInput): TichuGameRequestDto['teams'][0] {
    return {
        baseScore: team.baseScore,
        seats: [seatInputToDto(team.seats[0]), seatInputToDto(team.seats[1])],
    };
}

function seatInputToDto(seat: TichuSeatInput): TichuSeatRequestDto {
    const who =
        seat.participant.kind === 'player'
            ? { playerId: seat.participant.playerId }
            : { guestName: seat.participant.name };
    return { ...who, position: seat.position, call: seat.call, bombs: seat.bombs };
}

/** Wire response → domain model: the stored Game with its Play id, start time and scored teams. */
export function tichuGameFromDto(dto: TichuGameDto): TichuGame {
    return {
        playId: dto.playId,
        startedAt: new Date(dto.startedAt),
        beschiss: dto.beschiss,
        teams: [teamFromDto(dto.teams[0]), teamFromDto(dto.teams[1])],
    };
}

/** Wire team → domain team, shared with a Match's Games. */
export function teamFromDto(team: TichuGameDto['teams'][0]): TichuGameTeam {
    return {
        baseScore: team.baseScore,
        score: team.score,
        seats: [seatFromDto(team.seats[0]), seatFromDto(team.seats[1])],
    };
}

function seatFromDto(seat: TichuGameDto['teams'][0]['seats'][0]): TichuGameSeat {
    const participant: Participant =
        seat.playerId !== null
            ? { kind: 'player', playerId: seat.playerId, name: seat.name }
            : { kind: 'guest', name: seat.guestName };
    return { participant, position: seat.position, call: seat.call, bombs: seat.bombs };
}
