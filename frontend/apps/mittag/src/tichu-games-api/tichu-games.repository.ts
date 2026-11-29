import type { TichuGame, TichuGameInput } from '@/domain/tichu-game.domain.ts';
import { tichuGameDtoSchema } from '@/tichu-games-api/dtos/tichu-game.dto.ts';
import {
    tichuGameFromDto,
    tichuGameInputToDto,
} from '@/tichu-games-api/mappers/tichu-game.mapper.ts';
import { apiClient } from '@/shared/api/api-client.ts';

/**
 * The only layer that knows the Tichu Game endpoints and wire DTOs. The response is parsed
 * with zod and mapped to the domain model. Slugs are URL-encoded here so a caller can pass
 * them through unchanged.
 */
function tichuGamesUrl(slug: string): string {
    return `/api/circles/${encodeURIComponent(slug)}/tichu/games`;
}

/** Saves a Standalone Tichu Game for the line-up it picked; the server scores it and answers the stored Game. */
async function record(slug: string, input: TichuGameInput): Promise<TichuGame> {
    const { data } = await apiClient.post<unknown>(tichuGamesUrl(slug), tichuGameInputToDto(input));
    return tichuGameFromDto(tichuGameDtoSchema.parse(data));
}

export const TichuGamesRepository = {
    record,
};
