import { z } from 'zod';

/**
 * zod schemas describing the Tichu Game wire format (`/api/circles/<slug>/tichu/games`).
 * The response is parsed at the repository boundary so a contract drift fails loudly.
 */
const callDtoSchema = z.enum(['NONE', 'SMALL', 'GRAND']);

export type TichuCallDto = z.infer<typeof callDtoSchema>;

/** A Player seat carries the Player's id and name; a Guest seat carries only its name. */
const playerSeatDtoSchema = z.object({
    playerId: z.string(),
    name: z.string(),
    guestName: z.null(),
    position: z.number().int().nullable(),
    call: callDtoSchema,
    bombs: z.number().int(),
});

const guestSeatDtoSchema = z.object({
    playerId: z.null(),
    name: z.null(),
    guestName: z.string(),
    position: z.number().int().nullable(),
    call: callDtoSchema,
    bombs: z.number().int(),
});

const seatDtoSchema = z.union([playerSeatDtoSchema, guestSeatDtoSchema]);

/** One team of a stored Game: its base score, the scored total and the two seats. Shared with a Match's Games. */
export const teamDtoSchema = z.object({
    baseScore: z.number().int(),
    score: z.number().int(),
    seats: z.tuple([seatDtoSchema, seatDtoSchema]),
});

/** `POST /api/circles/<slug>/tichu/games` answers the stored Game with 201. */
export const tichuGameDtoSchema = z.object({
    playId: z.string(),
    startedAt: z.string().datetime({ offset: true }),
    beschiss: z.boolean(),
    teams: z.tuple([teamDtoSchema, teamDtoSchema]),
});

export type TichuGameDto = z.infer<typeof tichuGameDtoSchema>;

/** Wire seat of the request: exactly one of `playerId` and `guestName`. */
export type TichuSeatRequestDto = {
    position: number | null;
    call: TichuCallDto;
    bombs: number;
} & ({ playerId: string } | { guestName: string });

/** `POST /api/circles/<slug>/tichu/games` payload. */
export interface TichuGameRequestDto {
    beschiss: boolean;
    teams: [
        { baseScore: number; seats: [TichuSeatRequestDto, TichuSeatRequestDto] },
        { baseScore: number; seats: [TichuSeatRequestDto, TichuSeatRequestDto] },
    ];
}
