import { z } from 'zod';

import { REBEL_PRINCESS_PLAY_STATUSES } from '@/vocabulary/rebel-princess-play-status.enum.ts';

/**
 * A seat's total in a listed Play, as the card shows it. Only what the card reads is required, so a
 * change to the other fields the server sends with a standing does not cost the card.
 */
const seatTotalDtoSchema = z.object({
    seat: z.number().int(),
    total: z.number().int(),
});

/**
 * The Rebel Princess details of a Play in the Circle's recent and running lists
 * (`/api/circles/<slug>/plays/recent`, `/plays/running`). The fields the card shows are required: a
 * malformed Play falls back to the generic card.
 */
export const rebelPrincessPlayDetailsDtoSchema = z.object({
    status: z.enum(REBEL_PRINCESS_PLAY_STATUSES),
    roundCount: z.number().int(),
    standings: seatTotalDtoSchema.array(),
    winnerSeats: z.number().int().array(),
});

export type RebelPrincessPlayDetailsDto = z.infer<typeof rebelPrincessPlayDetailsDtoSchema>;
