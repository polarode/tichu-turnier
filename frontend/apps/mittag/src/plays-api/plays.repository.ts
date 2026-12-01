import type { GameType, LatestPlay, ListedPlay } from '@/domain/play.domain.ts';
import { latestPlayDtoSchema, listedPlayDtoSchema } from '@/plays-api/dtos/play.dto.ts';
import { latestPlayFromDto, listedPlayFromDto } from '@/plays-api/mappers/play.mapper.ts';
import { apiClient } from '@/shared/api/api-client.ts';

/**
 * The only layer that knows the Play endpoints and wire DTOs. Game-agnostic: the Game Type
 * is a parameter, so each game reads its own Plays through the same repository. Slugs are
 * URL-encoded here so a caller can pass them through unchanged.
 */
function playsUrl(slug: string): string {
    return `/api/circles/${encodeURIComponent(slug)}/plays`;
}

/** The latest Play of a Game Type in the Circle, or null when it has none (the server answers 204). */
async function latest(slug: string, gameType: GameType): Promise<LatestPlay | null> {
    const response = await apiClient.get<unknown>(`${playsUrl(slug)}/latest`, {
        params: { gameType },
    });
    if (response.status === 204) return null;
    return latestPlayFromDto(latestPlayDtoSchema.parse(response.data));
}

/** The Circle's most recent Plays of any Game Type, newest activity first, as the server orders them. */
async function recent(slug: string): Promise<ListedPlay[]> {
    const { data } = await apiClient.get<unknown>(`${playsUrl(slug)}/recent`);
    return listedPlayDtoSchema.array().parse(data).map(listedPlayFromDto);
}

/** The Circle's Plays still in progress (running Matches), newest activity first, as the server orders them. */
async function running(slug: string): Promise<ListedPlay[]> {
    const { data } = await apiClient.get<unknown>(`${playsUrl(slug)}/running`);
    return listedPlayDtoSchema.array().parse(data).map(listedPlayFromDto);
}

export const PlaysRepository = {
    latest,
    recent,
    running,
};
