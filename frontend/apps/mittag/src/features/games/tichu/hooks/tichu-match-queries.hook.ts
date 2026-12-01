import { type QueryClient, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import type { TichuGameInput } from '@/domain/tichu-game.domain.ts';
import type { NewTichuMatch, TichuMatch } from '@/domain/tichu-match.domain.ts';
import { playsQueryKey, tichuMatchQueryKey } from '@/shared/constants/query-keys.ts';
import { TichuMatchesRepository } from '@/tichu-matches-api/tichu-matches.repository.ts';

/** One Tichu Match of the Circle, by its Play id: its progress as the Circle sees it now. */
export function useTichuMatchQuery(slug: string, playId: string) {
    return useQuery({
        queryKey: tichuMatchQueryKey(slug, playId),
        queryFn: () => TichuMatchesRepository.get(slug, playId),
    });
}

/**
 * The answer handling of every Match change: the answered progress replaces the Match's key, and
 * the Circle's Plays are invalidated since the Match changed (or is new, as on create).
 */
function answeredBy(queryClient: QueryClient, slug: string, playId: string) {
    return (match: TichuMatch) => {
        queryClient.setQueryData(tichuMatchQueryKey(slug, playId), match);
        return queryClient.invalidateQueries({ queryKey: playsQueryKey(slug) });
    };
}

/** Starts a Match in the Circle, keyed by the Play the Match answers with. */
export function useCreateTichuMatch(slug: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: (input: NewTichuMatch) => TichuMatchesRepository.create(slug, input),
        onSuccess: (match) => answeredBy(queryClient, slug, match.playId)(match),
    });
}

/** Records one Game into a Match. */
export function useRecordTichuMatchGame(slug: string, playId: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: (input: TichuGameInput) =>
            TichuMatchesRepository.recordGame(slug, playId, input),
        onSuccess: answeredBy(queryClient, slug, playId),
    });
}

/**
 * Abandons a running Match: it ends without a winner and keeps its Games. A Match with no Game is
 * discarded instead (the answer is null): its progress leaves the cache and the Plays are refreshed.
 */
export function useAbandonTichuMatch(slug: string, playId: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: () => TichuMatchesRepository.abandon(slug, playId),
        onSuccess: (match) => {
            if (match !== null) return answeredBy(queryClient, slug, playId)(match);
            queryClient.removeQueries({ queryKey: tichuMatchQueryKey(slug, playId) });
            return queryClient.invalidateQueries({ queryKey: playsQueryKey(slug) });
        },
    });
}

/** Declares a running tied Match a draw. */
export function useDrawTichuMatch(slug: string, playId: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: () => TichuMatchesRepository.draw(slug, playId),
        onSuccess: answeredBy(queryClient, slug, playId),
    });
}

/** Reopens a finished Match so it runs again. */
export function useReopenTichuMatch(slug: string, playId: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: () => TichuMatchesRepository.reopen(slug, playId),
        onSuccess: answeredBy(queryClient, slug, playId),
    });
}
