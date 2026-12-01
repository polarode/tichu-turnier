import { Button } from '@tichu/ui/button.tsx';
import { useState } from 'react';

import { PlayCardFor } from '@/features/plays/components/play-card-for.component.tsx';
import { dayLabel, groupByDay } from '@/features/plays/day-groups.ts';
import { useRecentPlaysQuery } from '@/features/plays/hooks/play-queries.hook.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The Circle's last Plays, grouped by the day of their last activity. A background refresh that fails
 * keeps the list on screen; only a failed first load shows an error line.
 */
export function RecentPlaysList({ slug }: { slug: string }) {
    const { t, locale } = useI18n();
    const recent = useRecentPlaysQuery(slug);
    // The day labels are judged against the time the screen opened, read once like the Rematch window.
    const [now] = useState(() => new Date());

    if (recent.data === undefined) {
        if (recent.isError) {
            return (
                <div role="alert" className="flex flex-col items-start gap-3">
                    <p className="text-sm text-destructive">
                        {localizedErrorMessage(recent.error, t)}
                    </p>
                    <Button
                        type="button"
                        variant="outline"
                        size="touch"
                        onClick={() => void recent.refetch()}
                    >
                        {t('common.retry')}
                    </Button>
                </div>
            );
        }
        return <p className="text-muted-foreground">{t('common.loading')}</p>;
    }
    if (recent.data.length === 0) {
        return <p className="text-sm text-muted-foreground">{t('circles.home.empty')}</p>;
    }

    return (
        <section className="flex flex-col gap-4">
            <h2 className="text-lg font-semibold">{t('circles.home.recent')}</h2>
            {groupByDay(recent.data).map((group) => (
                <section key={group.day.getTime()} className="flex flex-col gap-2">
                    <h3 className="text-sm font-medium text-muted-foreground">
                        {dayLabel(group.day, now, locale, t)}
                    </h3>
                    <ul className="flex flex-col gap-1.5">
                        {group.plays.map((play) => (
                            <li key={play.playId}>
                                <PlayCardFor play={play} slug={slug} />
                            </li>
                        ))}
                    </ul>
                </section>
            ))}
        </section>
    );
}
