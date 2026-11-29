import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import type { NewCircle } from '@/domain/circle.domain.ts';
import { circleQueryKey, circlesQueryKey } from '@/shared/constants/query-keys.ts';

/** The Owner's Circle list. */
export const circlesQueryOptions = {
    queryKey: circlesQueryKey(),
    queryFn: () => CirclesRepository.list(),
};

/**
 * One Circle with the caller's access. Retry is off: an unknown slug answers NOT_FOUND
 * and must show "Circle not found" at once instead of waiting through backoff retries.
 */
export function circleQueryOptions(slug: string) {
    return {
        queryKey: circleQueryKey(slug),
        queryFn: () => CirclesRepository.get(slug),
        retry: false,
    };
}

export function useCircles() {
    return useQuery(circlesQueryOptions);
}

export function useCircle(slug: string) {
    return useQuery(circleQueryOptions(slug));
}

/** Creates a Circle; the list refetches so the new one shows up. */
export function useCreateCircle() {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: (input: NewCircle) => CirclesRepository.create(input),
        onSuccess: () => queryClient.invalidateQueries({ queryKey: circlesQueryKey() }),
    });
}

/** Renames a Circle; invalidates the list, which also covers the Circle's own key. */
export function useRenameCircle() {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: ({ slug, name }: { slug: string; name: string }) =>
            CirclesRepository.rename(slug, name),
        onSuccess: () => queryClient.invalidateQueries({ queryKey: circlesQueryKey() }),
    });
}

/** Replaces a Circle's Shared Login password; invalidates the Circle list and detail. */
export function useSetSharedLoginPassword() {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: ({ slug, password }: { slug: string; password: string }) =>
            CirclesRepository.setSharedLoginPassword(slug, password),
        onSuccess: () => queryClient.invalidateQueries({ queryKey: circlesQueryKey() }),
    });
}
