import type { ApiErrorCode } from '@/shared/api/api-error.ts';
import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';

/**
 * Maps every stable backend error code to the catalog key that localizes it. The
 * record is exhaustive over {@link ApiErrorCode}, so adding a code to the vocabulary
 * without a message is a compile error.
 */
export const ERROR_MESSAGE_KEYS: Record<ApiErrorCode, TranslationKey> = {
    UNKNOWN: 'error.unknown',
    NOT_FOUND: 'error.notFound',
    INVALID_INPUT: 'error.invalidInput',
    INVALID_CREDENTIALS: 'error.invalidCredentials',
    TOO_MANY_ATTEMPTS: 'error.tooManyAttempts',
    UNAUTHENTICATED: 'error.unauthenticated',
    FORBIDDEN: 'error.forbidden',
    SLUG_TAKEN: 'error.slugTaken',
    PLAYER_NAME_TAKEN: 'error.playerNameTaken',
    INVALID_LINE_UP: 'error.invalidLineUp',
    GAME_INVALID: 'error.gameInvalid',
    MATCH_STATE: 'error.matchState',
    PLAY_STATE: 'error.playState',
};

/** The catalog key for a backend error code; never returns a missing key. */
export function errorMessageKey(code: ApiErrorCode): TranslationKey {
    return ERROR_MESSAGE_KEYS[code];
}
