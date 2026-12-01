/**
 * Stable machine-readable error codes returned in the `code` member of the backend's
 * RFC 7807 problem responses. The frontend localizes against these, so they must never
 * be renamed without a backend change. Mittag starts with the generic and account codes;
 * game packages add their own as they arrive.
 */
export const ERROR_CODES = [
    'NOT_FOUND',
    'INVALID_INPUT',
    'INVALID_CREDENTIALS',
    'TOO_MANY_ATTEMPTS',
    'UNAUTHENTICATED',
    'FORBIDDEN',
    'SLUG_TAKEN',
    'PLAYER_NAME_TAKEN',
    'INVALID_LINE_UP',
    'GAME_INVALID',
    'MATCH_STATE',
    'PLAY_STATE',
] as const;

export type ErrorCode = (typeof ERROR_CODES)[number];

export function isErrorCode(value: unknown): value is ErrorCode {
    return typeof value === 'string' && (ERROR_CODES as readonly string[]).includes(value);
}
