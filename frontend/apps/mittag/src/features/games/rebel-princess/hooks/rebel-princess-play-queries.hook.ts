import { type QueryClient, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import type {
    NewRebelPrincessPlay,
    RebelPrincessPlay,
    RebelPrincessRoundInput,
} from '@/domain/rebel-princess-play.domain.ts';
import { playsQueryKey, rebelPrincessPlayQueryKey } from '@/shared/constants/query-keys.ts';
import { RebelPrincessPlaysRepository } from '@/rebel-princess-api/rebel-princess-plays.repository.ts';

/** One Rebel Princess Play of the Circle, by its Play id: its progress as the Circle sees it now. */
export function useRebelPrincessPlayQuery(slug: string, playId: string) {
    return useQuery({
        queryKey: rebelPrincessPlayQueryKey(slug, playId),
        queryFn: () => RebelPrincessPlaysRepository.get(slug, playId),
    });
}

/**
 * The answer handling of every Play change: the answered progress replaces the Play's key, and the
 * Circle's Plays are invalidated since the Play changed (or is new, as on start).
 */
function answeredBy(queryClient: QueryClient, slug: string, playId: string) {
    return (play: RebelPrincessPlay) => {
        queryClient.setQueryData(rebelPrincessPlayQueryKey(slug, playId), play);
        return queryClient.invalidateQueries({ queryKey: playsQueryKey(slug) });
    };
}

/** Starts a Play in the Circle, keyed by the Play the server answers with. */
export function useStartRebelPrincessPlay(slug: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: (input: NewRebelPrincessPlay) =>
            RebelPrincessPlaysRepository.create(slug, input),
        onSuccess: (play) => answeredBy(queryClient, slug, play.playId)(play),
    });
}

/** Records a Round at the end of a Play. */
export function useRecordRebelPrincessRound(slug: string, playId: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: (input: RebelPrincessRoundInput) =>
            RebelPrincessPlaysRepository.recordRound(slug, playId, input),
        onSuccess: answeredBy(queryClient, slug, playId),
    });
}

/** Replaces the Round with the given number. */
export function useCorrectRebelPrincessRound(slug: string, playId: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: (variables: { number: number; input: RebelPrincessRoundInput }) =>
            RebelPrincessPlaysRepository.correctRound(
                slug,
                playId,
                variables.number,
                variables.input,
            ),
        onSuccess: answeredBy(queryClient, slug, playId),
    });
}

/** Deletes the Round with the given number. */
export function useDeleteRebelPrincessRound(slug: string, playId: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: (number: number) =>
            RebelPrincessPlaysRepository.deleteRound(slug, playId, number),
        onSuccess: answeredBy(queryClient, slug, playId),
    });
}

/** Finishes a running Play, which then shows its winners. */
export function useFinishRebelPrincessPlay(slug: string, playId: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: () => RebelPrincessPlaysRepository.finish(slug, playId),
        onSuccess: answeredBy(queryClient, slug, playId),
    });
}

/**
 * Discards a running Play: it ends abandoned and keeps its Rounds. A Play with no Round is deleted
 * instead (the answer is null): its progress leaves the cache and the Plays are refreshed.
 */
export function useDiscardRebelPrincessPlay(slug: string, playId: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: () => RebelPrincessPlaysRepository.discard(slug, playId),
        onSuccess: (play) => {
            if (play !== null) return answeredBy(queryClient, slug, playId)(play);
            queryClient.removeQueries({ queryKey: rebelPrincessPlayQueryKey(slug, playId) });
            return queryClient.invalidateQueries({ queryKey: playsQueryKey(slug) });
        },
    });
}

/** Reopens a finished Play so it runs again. */
export function useReopenRebelPrincessPlay(slug: string, playId: string) {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: () => RebelPrincessPlaysRepository.reopen(slug, playId),
        onSuccess: answeredBy(queryClient, slug, playId),
    });
}
