import { useQuery } from '@tanstack/react-query';

import type { GameType } from '@/domain/play.domain.ts';
import { latestPlayQueryKey, recentPlaysQueryKey } from '@/shared/constants/query-keys.ts';
import { PlaysRepository } from '@/plays-api/plays.repository.ts';

/** The latest Play of one Game Type in the Circle, or null when it has none. */
export function latestPlayQueryOptions(slug: string, gameType: GameType) {
    return {
        queryKey: latestPlayQueryKey(slug, gameType),
        queryFn: () => PlaysRepository.latest(slug, gameType),
    };
}

export function useLatestPlayQuery(slug: string, gameType: GameType) {
    return useQuery(latestPlayQueryOptions(slug, gameType));
}

/**
 * The Circle's most recent Plays. Always treated as stale and refetched on window focus and every
 * 30 s while the page is visible (polling pauses in the background), so a Game saved on another
 * phone shows up soon after.
 */
export function recentPlaysQueryOptions(slug: string) {
    return {
        queryKey: recentPlaysQueryKey(slug),
        queryFn: () => PlaysRepository.recent(slug),
        staleTime: 0,
        refetchOnWindowFocus: true,
        refetchInterval: 30_000,
    };
}

export function useRecentPlaysQuery(slug: string) {
    return useQuery(recentPlaysQueryOptions(slug));
}
