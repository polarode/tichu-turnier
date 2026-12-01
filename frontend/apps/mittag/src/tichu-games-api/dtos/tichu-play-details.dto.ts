import { z } from 'zod';

import { MATCH_STATUSES } from '@/vocabulary/match-status.enum.ts';

const teamDto = z.object({ score: z.number().int() });

/** The seat details the backend sends with a Tichu Play. A seat whose position is 1 finished first. */
const seatDetailsDtoSchema = z.object({
    seat: z.number().int(),
    position: z.number().int().nullable(),
    call: z.enum(['NONE', 'SMALL', 'GRAND']),
    bombs: z.number().int(),
});

/** The table has four seats, so the seat details carry four. */
export const tichuPlaySeatsDtoSchema = z.array(seatDetailsDtoSchema).length(4);

/**
 * The Tichu details of a recent Standalone Game (`details` of `/api/circles/<slug>/plays/recent`).
 * Only the team scores are required. The flags and the seats are read on their own by the mapper, so
 * an invalid one costs only itself and the scores still show.
 */
export const tichuPlayDetailsDtoSchema = z.object({
    teams: z.tuple([teamDto, teamDto]),
    beschiss: z.unknown().optional(),
    doubleWin: z.unknown().optional(),
    seats: z.unknown().optional(),
});

export type TichuPlayDetailsDto = z.infer<typeof tichuPlayDetailsDtoSchema>;

/**
 * The details of a Tichu Match in a Play (`details` of the recent and running lists, `kind` `MATCH`).
 * Every field is required: a malformed Match falls back to the generic card.
 */
export const tichuMatchPlayDetailsDtoSchema = z.object({
    kind: z.literal('MATCH'),
    target: z.number().int(),
    status: z.enum(MATCH_STATUSES),
    winningSide: z.union([z.literal(0), z.literal(1)]).nullable(),
    totals: z.tuple([z.number().int(), z.number().int()]),
    gameCount: z.number().int(),
});

export type TichuMatchPlayDetailsDto = z.infer<typeof tichuMatchPlayDetailsDtoSchema>;
