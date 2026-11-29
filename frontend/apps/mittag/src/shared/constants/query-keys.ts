/** Centralized TanStack Query keys so invalidation stays consistent across features. */
export const QueryKeys = {
    SESSION: 'session',
} as const;

/** Key for the current account session. */
export const sessionQueryKey = () => [QueryKeys.SESSION] as const;
