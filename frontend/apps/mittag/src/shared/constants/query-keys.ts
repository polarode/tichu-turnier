/** Centralized TanStack Query keys so invalidation stays consistent across features. */
export const QueryKeys = {
    SESSION: 'session',
    CIRCLES: 'circles',
    PLAYERS: 'players',
    PLAYS: 'plays',
} as const;

/** Key for the current account session. */
export const sessionQueryKey = () => [QueryKeys.SESSION] as const;

/** Key for the Owner's Circle list. Every Circle key starts with it, so invalidating the list also covers details. */
export const circlesQueryKey = () => [QueryKeys.CIRCLES] as const;

/** Key for one Circle, by slug (the list key is a prefix of it). */
export const circleQueryKey = (slug: string) => [QueryKeys.CIRCLES, slug] as const;

/** Key for one Circle's Players, by slug. Adding a Player updates this key in place. */
export const playersQueryKey = (slug: string) => [QueryKeys.PLAYERS, slug] as const;

/** Key prefix for one Circle's Plays, by slug. Every Play key starts with it, so invalidating it covers all Game Types. */
export const playsQueryKey = (slug: string) => [QueryKeys.PLAYS, slug] as const;

/** Key for the Circle's most recent Plays of any Game Type. */
export const recentPlaysQueryKey = (slug: string) => [...playsQueryKey(slug), 'recent'] as const;

/** Key for the Circle's Plays still in progress, such as its running Matches. */
export const runningPlaysQueryKey = (slug: string) => [...playsQueryKey(slug), 'running'] as const;

/** Key for one Tichu Match of a Circle. Under the Circle's Plays, so invalidating the Plays refreshes it too. */
export const tichuMatchQueryKey = (slug: string, playId: string) =>
    [...playsQueryKey(slug), 'tichu-match', playId] as const;

/** Key for one Rebel Princess Play of a Circle. Under the Circle's Plays, so invalidating the Plays refreshes it too. */
export const rebelPrincessPlayQueryKey = (slug: string, playId: string) =>
    [...playsQueryKey(slug), 'rebel-princess', playId] as const;

/** Key for the latest Play of one Game Type in a Circle. */
export const latestPlayQueryKey = (slug: string, gameType: string) =>
    [...playsQueryKey(slug), 'latest', gameType] as const;
