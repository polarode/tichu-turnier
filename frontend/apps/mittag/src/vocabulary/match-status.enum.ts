/**
 * Where a Tichu Match stands. Mirrors the backend enum so the domain model, the DTO schema
 * and the UI reference one source of truth.
 */
export const MatchStatus = {
    RUNNING: 'RUNNING',
    WON: 'WON',
    DRAW: 'DRAW',
    ABANDONED: 'ABANDONED',
} as const;

export type MatchStatus = (typeof MatchStatus)[keyof typeof MatchStatus];

export const MATCH_STATUSES = [
    MatchStatus.RUNNING,
    MatchStatus.WON,
    MatchStatus.DRAW,
    MatchStatus.ABANDONED,
] as const;
