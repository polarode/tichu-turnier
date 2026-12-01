import type { LatestPlay, Participant, PlaySeat, ListedPlay } from '@/domain/play.domain.ts';
import type { LatestPlayDto, ListedPlayDto, SeatDto } from '@/plays-api/dtos/play.dto.ts';

/** Wire response → domain model: the latest Play with its participants in seat order. */
export function latestPlayFromDto(dto: LatestPlayDto): LatestPlay {
    return {
        playId: dto.playId,
        startedAt: new Date(dto.startedAt),
        lastActivityAt: new Date(dto.lastActivityAt),
        participants: dto.participants.map(seatFromDto),
    };
}

/** Wire response → domain model: a listed Play, its Game Type and details kept as they came. */
export function listedPlayFromDto(dto: ListedPlayDto): ListedPlay {
    return {
        playId: dto.playId,
        gameType: dto.gameType,
        startedAt: new Date(dto.startedAt),
        lastActivityAt: new Date(dto.lastActivityAt),
        participants: dto.participants.map(seatFromDto),
        details: dto.details,
    };
}

/** One wire seat → domain seat: a Player by id and name, a Guest by name. */
export function seatFromDto(seat: SeatDto): PlaySeat {
    const participant: Participant =
        seat.playerId !== null
            ? { kind: 'player', playerId: seat.playerId, name: seat.name }
            : { kind: 'guest', name: seat.guestName };
    return { seat: seat.seat, participant };
}
