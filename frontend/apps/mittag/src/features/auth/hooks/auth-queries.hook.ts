import { type QueryClient, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import type { Account, Credentials } from '@/domain/account.domain.ts';
import { ApiError } from '@/shared/api/api-error.ts';
import { circlesQueryKey, sessionQueryKey } from '@/shared/constants/query-keys.ts';

/**
 * Resolves the current account from the session cookie. A 401 is a normal "not signed
 * in" outcome, not an error: it resolves to null so guarded screens can redirect instead
 * of showing a failure.
 */
async function fetchSession(): Promise<Account | null> {
    try {
        return await AuthRepository.session();
    } catch (error) {
        if (error instanceof ApiError && error.code === 'UNAUTHENTICATED') return null;
        throw error;
    }
}

/**
 * Query options for the current session, shared by every reader so they all use one cache
 * entry. Retry is off: a signed-out visitor must not wait through backoff retries.
 */
export const sessionQueryOptions = {
    queryKey: sessionQueryKey(),
    queryFn: fetchSession,
    retry: false,
    staleTime: 5 * 60_000,
};

/** The current account, or null when nobody is signed in. Reads the cache the route guard filled. */
export function useSession() {
    return useQuery(sessionQueryOptions);
}

export function useLogin() {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: (credentials: Credentials) => AuthRepository.login(credentials),
        onSuccess: (account) => {
            queryClient.setQueryData(sessionQueryKey(), account);
            forgetCircles(queryClient);
        },
    });
}

export function useLogout() {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: () => AuthRepository.logout(),
        onSuccess: () => {
            queryClient.setQueryData(sessionQueryKey(), null);
            forgetCircles(queryClient);
        },
    });
}

/**
 * The Circles were read as the previous account, so their access no longer holds: a Circle
 * page must ask again instead of showing a cached home to the wrong visitor.
 */
function forgetCircles(queryClient: QueryClient) {
    queryClient.removeQueries({ queryKey: circlesQueryKey() });
}
