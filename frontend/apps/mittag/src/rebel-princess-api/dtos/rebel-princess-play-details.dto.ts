import { z } from 'zod';

import {
    REBEL_PRINCESS_PLAY_STATUSES,
    standingDtoSchema,
} from '@/rebel-princess-api/dtos/rebel-princess-play.dto.ts';

/**
 * The Rebel Princess details of a Play in the Circle's recent and running lists
 * (`/api/circles/<slug>/plays/recent`, `/plays/running`). Every field is required: a malformed Play
 * falls back to the generic card.
 */
export const rebelPrincessPlayDetailsDtoSchema = z.object({
    status: z.enum(REBEL_PRINCESS_PLAY_STATUSES),
    roundCount: z.number().int(),
    standings: standingDtoSchema.array(),
    winnerSeats: z.number().int().array(),
});

export type RebelPrincessPlayDetailsDto = z.infer<typeof rebelPrincessPlayDetailsDtoSchema>;
