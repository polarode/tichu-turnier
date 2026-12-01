import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';

/** An action the table takes on a Match from its menu or banner; each one asks for a confirmation first. */
export type MatchAction = 'abandon' | 'draw' | 'reopen';

/**
 * The catalog label of each action: the menu item names it, and the confirmation's button repeats it.
 */
export const MATCH_ACTION_LABEL = {
    abandon: 'tichu.match.abandon',
    draw: 'tichu.match.declareDraw',
    reopen: 'tichu.match.reopen',
} as const satisfies Record<MatchAction, TranslationKey>;
