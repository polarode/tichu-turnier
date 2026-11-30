import type { ComponentType } from 'react';

import type { GameType, RecentPlay } from '@/domain/play.domain.ts';
import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';

/**
 * What the app shows for one Game Type: its name, its icon, where a new Play starts and the card
 * that shows one of its Plays in the recent list.
 */
export interface GameDescriptor {
    type: GameType;
    nameKey: TranslationKey;
    icon: ComponentType<{ className?: string }>;
    /** Path of the route that starts a new Play of this Game Type. */
    newPlayRoute: string;
    /** The card of one Play of this Game Type in the recent list. */
    PlayCard: ComponentType<{ play: RecentPlay }>;
}
