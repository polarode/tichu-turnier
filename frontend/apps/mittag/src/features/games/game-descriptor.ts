import type { ComponentType } from 'react';

import type { GameType, RecentPlay } from '@/domain/play.domain.ts';
import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';

/**
 * What the app shows for one Game Type: its name, its icon, where a new Play starts and
 * how a finished or running Play is summarised in lists.
 */
export interface GameDescriptor {
    type: GameType;
    nameKey: TranslationKey;
    icon: ComponentType<{ className?: string }>;
    /** Path of the route that starts a new Play of this Game Type. */
    newPlayRoute: string;
    PlaySummary: ComponentType<{ play: RecentPlay }>;
}
