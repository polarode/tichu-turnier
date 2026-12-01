import type { ComponentType } from 'react';

import type { GameType, ListedPlay } from '@/domain/play.domain.ts';
import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';

/**
 * What the app shows for one Game Type: its name, its icon, where a new Play starts and the card
 * that shows one of its listed Plays on the Circle home.
 */
export interface GameDescriptor {
    type: GameType;
    nameKey: TranslationKey;
    icon: ComponentType<{ className?: string }>;
    /** Path of the route that starts a new Play of this Game Type. */
    newPlayRoute: string;
    /**
     * The card of one listed Play of this Game Type on the Circle home. `slug` is the Circle the Play
     * belongs to.
     */
    PlayCard: ComponentType<{ play: ListedPlay; slug: string }>;
}
