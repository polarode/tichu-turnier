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

export const seatDtoSchema = z.union([playerSeatDtoSchema, guestSeatDtoSchema]);

/** One seat on the wire: a Player seat carries the id and name, a Guest seat the name only. */
export type SeatDto = z.infer<typeof seatDtoSchema>;

/** `GET /api/circles/<slug>/plays/latest?gameType=<TYPE>` answers the Play with 200, or 204 without a body. */
export const latestPlayDtoSchema = z.object({
    playId: z.string(),
    startedAt: z.string().datetime({ offset: true }),
    lastActivityAt: z.string().datetime({ offset: true }),
    participants: seatDtoSchema.array(),
});

export type LatestPlayDto = z.infer<typeof latestPlayDtoSchema>;

/**
 * `GET /api/circles/<slug>/plays/recent` answers the Circle's most recent Plays of any Game Type, and
 * `GET /api/circles/<slug>/plays/running` the Plays still in progress, in the same shape.
 * `details` is the Game Type's own payload, opaque here: each descriptor parses it.
 */
export const listedPlayDtoSchema = z.object({
    playId: z.string(),
    gameType: z.string(),
    startedAt: z.string().datetime({ offset: true }),
    lastActivityAt: z.string().datetime({ offset: true }),
    participants: seatDtoSchema.array(),
    details: z.unknown().nullable(),
});

export type ListedPlayDto = z.infer<typeof listedPlayDtoSchema>;
