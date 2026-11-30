import { useQuery } from '@tanstack/react-query';

import type { GameType } from '@/domain/play.domain.ts';
import { latestPlayQueryKey } from '@/shared/constants/query-keys.ts';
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
