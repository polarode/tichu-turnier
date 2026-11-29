import type { Player } from '@/domain/player.domain.ts';
import { newPlayerToDto, playerDtoToDomain } from '@/players-api/mappers/player.mapper.ts';
import { playerDtoSchema, playerListDtoSchema } from '@/players-api/dtos/player.dto.ts';
import { apiClient } from '@/shared/api/api-client.ts';

/**
 * The only layer that knows the Player endpoints and wire DTOs. Each function parses the
 * response with zod and maps it to the domain model. Slugs are URL-encoded here so a
 * caller can pass them through unchanged.
 */
function playersUrl(slug: string): string {
    return `/api/circles/${encodeURIComponent(slug)}/players`;
}

/** The Circle's Players, sorted by name. */
async function list(slug: string): Promise<Player[]> {
    const { data } = await apiClient.get<unknown>(playersUrl(slug));
    return playerListDtoSchema.parse(data).players.map(playerDtoToDomain);
}

/** Creates a Player in the Circle and seats them in it; a taken name rejects with `PLAYER_NAME_TAKEN`. */
async function add(slug: string, name: string): Promise<Player> {
    const { data } = await apiClient.post<unknown>(playersUrl(slug), newPlayerToDto(name));
    return playerDtoToDomain(playerDtoSchema.parse(data));
}

export const PlayersRepository = {
    list,
    add,
};
