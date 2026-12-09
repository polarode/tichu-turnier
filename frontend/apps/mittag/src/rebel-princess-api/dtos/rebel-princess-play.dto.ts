import { z } from 'zod';

import { seatDtoSchema } from '@/plays-api/dtos/play.dto.ts';
import { PRINCESSES, type Princess } from '@/vocabulary/princess.enum.ts';
import { REBEL_PRINCESS_PLAY_STATUSES } from '@/vocabulary/rebel-princess-play-status.enum.ts';
import { ROUND_CARDS, type RoundCard } from '@/vocabulary/round-card.enum.ts';

/**
 * zod schemas describing the Rebel Princess Play wire format (`/api/circles/<slug>/rebel-princess/plays`).
 * Every progress answer is parsed at the repository boundary so a contract drift fails loudly.
 */
const roundSeatDtoSchema = z.object({
    seat: z.number().int(),
    proposals: z.number().int(),
    princess: z.enum(PRINCESSES).nullable(),
});

const roundDtoSchema = z.object({
    number: z.number().int(),
    card: z.enum(ROUND_CARDS),
    recordedAt: z.string().datetime({ offset: true }),
    // A backend deployed before the flag sends none, which reads as a Round that was not flagged.
    beschiss: z.boolean().default(false),
    seats: roundSeatDtoSchema.array(),
});

const standingDtoSchema = z.object({
    seat: z.number().int(),
    total: z.number().int(),
    roundsPlayed: z.number().int(),
    average: z.number(),
});

/**
 * The progress of a Play: answered by start (201), get, record and correct a Round (201 and 200), delete
 * a Round, finish, and reopen. `finishedAt` is set only once the Play is over.
 */
export const rebelPrincessPlayDtoSchema = z.object({
    playId: z.string(),
    status: z.enum(REBEL_PRINCESS_PLAY_STATUSES),
    startedAt: z.string().datetime({ offset: true }),
    lastActivityAt: z.string().datetime({ offset: true }),
    finishedAt: z.string().datetime({ offset: true }).nullable(),
    participants: seatDtoSchema.array(),
    rounds: roundDtoSchema.array(),
    totals: standingDtoSchema.array(),
    winners: seatDtoSchema.array(),
});

export type RebelPrincessPlayDto = z.infer<typeof rebelPrincessPlayDtoSchema>;

/** Wire seat of a start or Round request: exactly one of `playerId` and `guestName`. */
export type RebelPrincessSeatRequestDto = { playerId: string } | { guestName: string };

/** `POST /api/circles/<slug>/rebel-princess/plays` payload: the seats in seat order. */
export interface NewRebelPrincessPlayRequestDto {
    seats: RebelPrincessSeatRequestDto[];
}

/** One seat of a Round request: its holder, its Proposals and its Princess, null when none. */
export type RebelPrincessRoundSeatRequestDto = RebelPrincessSeatRequestDto & {
    proposals: number;
    princess: Princess | null;
};

/** `POST` and `PUT .../rounds` payload: the Round Card, whether it is a Beschiss, and every seat in seat order. */
export interface RebelPrincessRoundRequestDto {
    card: RoundCard;
    beschiss: boolean;
    seats: RebelPrincessRoundSeatRequestDto[];
}
