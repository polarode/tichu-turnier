import type { RecentPlay } from '@/domain/play.domain.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** The summary of a Play without a known Game Type or readable details: the participants' names in seat order. */
export function PlayFallbackSummary({ play }: { play: RecentPlay }) {
    const { t } = useI18n();
    const names = [...play.participants]
        .sort((a, b) => a.seat - b.seat)
        .map((seat) => seat.participant.name);
    return <span>{names.join(t('plays.separator'))}</span>;
}
