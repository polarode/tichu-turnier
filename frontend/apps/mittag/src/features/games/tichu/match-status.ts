import type { BadgeProps } from '@tichu/ui/badge.tsx';

import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';
import { MatchStatus } from '@/vocabulary/match-status.enum.ts';

/** The badge tone and the label of each Match status, shared by the progress screen and the Match cards. */
export const MATCH_STATUS_BADGE: Record<
    MatchStatus,
    { variant: NonNullable<BadgeProps['variant']>; label: TranslationKey }
> = {
    [MatchStatus.RUNNING]: { variant: 'secondary', label: 'tichu.match.statusRunning' },
    [MatchStatus.WON]: { variant: 'success', label: 'tichu.match.statusWon' },
    [MatchStatus.DRAW]: { variant: 'warning', label: 'tichu.match.statusDraw' },
    [MatchStatus.ABANDONED]: { variant: 'muted', label: 'tichu.match.statusAbandoned' },
};
