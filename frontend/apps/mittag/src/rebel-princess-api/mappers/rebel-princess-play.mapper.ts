import type { Participant } from '@/domain/play.domain.ts';
import type {
    NewRebelPrincessPlay,
    RebelPrincessPlay,
    RebelPrincessRound,
    RebelPrincessRoundInput,
    RebelPrincessStanding,
} from '@/domain/rebel-princess-play.domain.ts';
import type {
    NewRebelPrincessPlayRequestDto,
    RebelPrincessPlayDto,
    RebelPrincessRoundRequestDto,
    RebelPrincessSeatRequestDto,
} from '@/rebel-princess-api/dtos/rebel-princess-play.dto.ts';
import { seatFromDto } from '@/plays-api/mappers/play.mapper.ts';

/** Pure mapping functions. Unit-tested in isolation (see `__tests__`). */

/** Domain input → wire payload: a Player seat sends its id only, a Guest seat its name only. */
export function newRebelPrincessPlayToDto(
    input: NewRebelPrincessPlay,
): NewRebelPrincessPlayRequestDto {
    return { seats: input.seats.map(participantToDto) };
}

/** Domain input → wire payload: the Round Card, its Beschiss mark and each seat with its holder, Proposals and Princess. */
export function rebelPrincessRoundInputToDto(
    input: RebelPrincessRoundInput,
): RebelPrincessRoundRequestDto {
    return {
        card: input.card,
        beschiss: input.beschiss,
        seats: input.seats.map((seat) => ({
            ...participantToDto(seat.participant),
            proposals: seat.proposals,
            princess: seat.princess,
        })),
    };
}

function participantToDto(participant: Participant): RebelPrincessSeatRequestDto {
    return participant.kind === 'player'
        ? { playerId: participant.playerId }
        : { guestName: participant.name };
}

/** Wire response → domain model: the Play's progress with its participants, Rounds oldest first and standings. */
export function rebelPrincessPlayFromDto(dto: RebelPrincessPlayDto): RebelPrincessPlay {
    return {
        playId: dto.playId,
        status: dto.status,
        startedAt: new Date(dto.startedAt),
        lastActivityAt: new Date(dto.lastActivityAt),
        finishedAt: dto.finishedAt === null ? null : new Date(dto.finishedAt),
        participants: dto.participants.map(seatFromDto),
        rounds: dto.rounds.map((round): RebelPrincessRound => ({
            number: round.number,
            card: round.card,
            recordedAt: new Date(round.recordedAt),
            beschiss: round.beschiss,
            seats: round.seats.map((seat) => ({
                seat: seat.seat,
                proposals: seat.proposals,
                princess: seat.princess,
            })),
        })),
        standings: dto.totals.map((total): RebelPrincessStanding => ({
            seat: total.seat,
            total: total.total,
            roundsPlayed: total.roundsPlayed,
            average: total.average,
        })),
        winners: dto.winners.map(seatFromDto),
    };
}
