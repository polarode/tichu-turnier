import { useMutation, useQueryClient } from '@tanstack/react-query';

import type { TichuGameInput } from '@/domain/tichu-game.domain.ts';
import { playsQueryKey } from '@/shared/constants/query-keys.ts';
import { TichuGamesRepository } from '@/tichu-games-api/tichu-games.repository.ts';

/**
 * Saves a Standalone Tichu Game in the Circle. The Game is a new Play, so on success the
 * Circle's Play reads (the latest Tichu Play behind the Rematch) are invalidated and refetched.
 */
export function useRecordTichuGame(slug: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: (input: TichuGameInput) => TichuGamesRepository.record(slug, input),
        onSuccess: () => queryClient.invalidateQueries({ queryKey: playsQueryKey(slug) }),
    });
}
