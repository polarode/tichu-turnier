import { z } from 'zod';

import { seatDtoSchema } from '@/plays-api/dtos/play.dto.ts';
import { teamDtoSchema } from '@/tichu-games-api/dtos/tichu-game.dto.ts';
import { MATCH_STATUSES } from '@/vocabulary/match-status.enum.ts';

/**
 * zod schemas describing the Tichu Match wire format (`/api/circles/<slug>/tichu/matches`). Every
 * progress answer is parsed at the repository boundary so a contract drift fails loudly.
 */
const matchGameDtoSchema = z.object({
    number: z.number().int(),
    recordedAt: z.string().datetime({ offset: true }),
    beschiss: z.boolean(),
    doubleWin: z.boolean(),
    teams: z.tuple([teamDtoSchema, teamDtoSchema]),
});

/**
 * The progress of a Match: answered by create (201), get, record a Game (201) and by abandon, draw
 * and reopen (200). `winningSide` is set only for a WON Match; `finishedAt` only once it is over.
 */
export const tichuMatchDtoSchema = z.object({
    playId: z.string(),
    target: z.number().int(),
    status: z.enum(MATCH_STATUSES),
    winningSide: z.union([z.literal(0), z.literal(1)]).nullable(),
    totals: z.tuple([z.number().int(), z.number().int()]),
    tie: z.boolean(),
    startedAt: z.string().datetime({ offset: true }),
    lastActivityAt: z.string().datetime({ offset: true }),
    finishedAt: z.string().datetime({ offset: true }).nullable(),
    lineUp: seatDtoSchema.array(),
    games: matchGameDtoSchema.array(),
});

export type TichuMatchDto = z.infer<typeof tichuMatchDtoSchema>;

/** Wire seat of the create request: exactly one of `playerId` and `guestName`. */
export type TichuMatchSeatRequestDto = { playerId: string } | { guestName: string };

/** `POST /api/circles/<slug>/tichu/matches` payload: the target and the four seats in seat order. */
export interface TichuMatchRequestDto {
    target: number;
    seats: [
        TichuMatchSeatRequestDto,
        TichuMatchSeatRequestDto,
        TichuMatchSeatRequestDto,
        TichuMatchSeatRequestDto,
    ];
}
