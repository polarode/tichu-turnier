import { useMutation } from '@tanstack/react-query';

import type { TichuGameInput } from '@/domain/tichu-game.domain.ts';
import { TichuGamesRepository } from '@/tichu-games-api/tichu-games.repository.ts';

/**
 * Saves a Standalone Tichu Game in the Circle. The Game is not cached yet (no list reads it),
 * so nothing is invalidated on success.
 */
export function useRecordTichuGame(slug: string) {
    return useMutation({
        mutationFn: (input: TichuGameInput) => TichuGamesRepository.record(slug, input),
    });
}
