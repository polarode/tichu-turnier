import type { GameType, LatestPlay, RecentPlay } from '@/domain/play.domain.ts';
import { latestPlayDtoSchema, recentPlayDtoSchema } from '@/plays-api/dtos/play.dto.ts';
import { latestPlayFromDto, recentPlayFromDto } from '@/plays-api/mappers/play.mapper.ts';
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

/** The Circle's most recent Plays of any Game Type, newest first, as the server orders them. */
async function recent(slug: string): Promise<RecentPlay[]> {
    const { data } = await apiClient.get<unknown>(`${playsUrl(slug)}/recent`);
    return recentPlayDtoSchema.array().parse(data).map(recentPlayFromDto);
}

export const PlaysRepository = {
    latest,
    recent,
};
