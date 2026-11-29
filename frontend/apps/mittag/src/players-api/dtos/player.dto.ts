import { z } from 'zod';

/**
 * zod schemas describing the Player wire format. Responses are parsed at the repository
 * boundary so a contract drift fails loudly instead of leaking `any` through the app.
 */
export const playerDtoSchema = z.object({
    id: z.string(),
    name: z.string(),
});

export type PlayerDto = z.infer<typeof playerDtoSchema>;

/** `GET /api/circles/<slug>/players` answers the Circle's Players sorted by name. */
export const playerListDtoSchema = z.object({
    players: playerDtoSchema.array(),
});

export type PlayerListDto = z.infer<typeof playerListDtoSchema>;

/** `POST /api/circles/<slug>/players` payload. */
export interface NewPlayerRequestDto {
    name: string;
}
