import type { BadgeProps } from '@tichu/ui/badge.tsx';

import type { RebelPrincessPlayStatus } from '@/domain/rebel-princess-play.domain.ts';
import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';

/** The badge tone and the label of each Play status, shared by the progress screen and the Play cards. */
export const PLAY_STATUS_BADGE: Record<
    RebelPrincessPlayStatus,
    { variant: NonNullable<BadgeProps['variant']>; label: TranslationKey }
> = {
    RUNNING: { variant: 'secondary', label: 'rebelPrincess.progress.status.RUNNING' },
    FINISHED: { variant: 'success', label: 'rebelPrincess.progress.status.FINISHED' },
    ABANDONED: { variant: 'muted', label: 'rebelPrincess.progress.status.ABANDONED' },
};
