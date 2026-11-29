/** Centralized TanStack Query keys so invalidation stays consistent across features. */
export const QueryKeys = {
    SESSION: 'session',
    CIRCLES: 'circles',
} as const;

/** Key for the current account session. */
export const sessionQueryKey = () => [QueryKeys.SESSION] as const;

/** Key for the Owner's Circle list. Every Circle key starts with it, so invalidating the list also covers details. */
export const circlesQueryKey = () => [QueryKeys.CIRCLES] as const;

/** Key for one Circle, by slug (the list key is a prefix of it). */
export const circleQueryKey = (slug: string) => [QueryKeys.CIRCLES, slug] as const;
