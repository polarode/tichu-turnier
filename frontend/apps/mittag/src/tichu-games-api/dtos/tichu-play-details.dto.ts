import { z } from 'zod';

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
 * The Tichu details of a recent Play (`details` of `/api/circles/<slug>/plays/recent`). Only the
 * team scores are required. The flags and the seats are read on their own by the mapper, so an
 * invalid one costs only itself and the scores still show.
 */
export const tichuPlayDetailsDtoSchema = z.object({
    teams: z.tuple([teamDto, teamDto]),
    beschiss: z.unknown().optional(),
    doubleWin: z.unknown().optional(),
    seats: z.unknown().optional(),
});

export type TichuPlayDetailsDto = z.infer<typeof tichuPlayDetailsDtoSchema>;
