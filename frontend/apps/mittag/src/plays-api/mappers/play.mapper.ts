import type { LatestPlay, Participant, PlaySeat } from '@/domain/play.domain.ts';
import type { LatestPlayDto } from '@/plays-api/dtos/play.dto.ts';

/** Wire response → domain model: the latest Play with its participants in seat order. */
export function latestPlayFromDto(dto: LatestPlayDto): LatestPlay {
    return {
        playId: dto.playId,
        startedAt: new Date(dto.startedAt),
        participants: dto.participants.map(seatFromDto),
    };
}

function seatFromDto(seat: LatestPlayDto['participants'][number]): PlaySeat {
    const participant: Participant =
        seat.playerId !== null
            ? { kind: 'player', playerId: seat.playerId, name: seat.name }
            : { kind: 'guest', name: seat.guestName };
    return { seat: seat.seat, participant };
}
