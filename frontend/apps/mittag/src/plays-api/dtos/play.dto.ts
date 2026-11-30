import { z } from 'zod';

/**
 * zod schemas describing the Play wire format (`/api/circles/<slug>/plays/latest`). A Player
 * seat carries the Player's id and name; a Guest seat carries only its name.
 */
const playerSeatDtoSchema = z.object({
    seat: z.number().int(),
    playerId: z.string(),
    name: z.string(),
    guestName: z.null(),
});

const guestSeatDtoSchema = z.object({
    seat: z.number().int(),
    playerId: z.null(),
    name: z.null(),
    guestName: z.string(),
});

const seatDtoSchema = z.union([playerSeatDtoSchema, guestSeatDtoSchema]);

/** `GET /api/circles/<slug>/plays/latest?gameType=<TYPE>` answers the Play with 200, or 204 without a body. */
export const latestPlayDtoSchema = z.object({
    playId: z.string(),
    startedAt: z.string().datetime({ offset: true }),
    participants: seatDtoSchema.array(),
});

export type LatestPlayDto = z.infer<typeof latestPlayDtoSchema>;
