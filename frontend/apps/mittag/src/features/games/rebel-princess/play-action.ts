import { Ban, Flag, RotateCcw, type LucideIcon } from 'lucide-react';

import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';

/** An action the table takes on a Rebel Princess Play from its menu; each one asks for a confirmation first. */
export type PlayAction = 'finish' | 'discard' | 'reopen';

/**
 * The catalog label of each action: the menu item names it, and the confirmation's button repeats it.
 */
export const PLAY_ACTION_LABEL = {
    finish: 'rebelPrincess.progress.finish',
    discard: 'rebelPrincess.progress.discard',
    reopen: 'rebelPrincess.progress.reopen',
} as const satisfies Record<PlayAction, TranslationKey>;

/** The icon of each action, shown in the Play's menu. */
export const PLAY_ACTION_ICON = {
    finish: Flag,
    discard: Ban,
    reopen: RotateCcw,
} as const satisfies Record<PlayAction, LucideIcon>;
