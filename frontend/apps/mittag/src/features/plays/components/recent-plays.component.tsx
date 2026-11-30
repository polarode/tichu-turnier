import { Button } from '@tichu/ui/button.tsx';
import { useState } from 'react';

import type { RecentPlay } from '@/domain/play.domain.ts';
import { GAMES } from '@/features/games/games.ts';
import { PlayFallbackSummary } from '@/features/plays/components/play-fallback-summary.component.tsx';
import { dayLabel, groupByDay } from '@/features/plays/day-groups.ts';
import { useRecentPlaysQuery } from '@/features/plays/hooks/play-queries.hook.ts';
import { timeOfDay } from '@/features/plays/time-of-day.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The Circle's last Plays, grouped by day. A background refresh that fails keeps the list on
 * screen; only a failed first load shows an error line.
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
                    <ul className="flex flex-col gap-2">
                        {group.plays.map((play) => (
                            <RecentPlayRow key={play.playId} play={play} />
                        ))}
                    </ul>
                </section>
            ))}
        </section>
    );
}

/** One Play: its time of day and its Game Type's summary, or the names when the Game Type is unknown. */
function RecentPlayRow({ play }: { play: RecentPlay }) {
    const { locale } = useI18n();
    const Summary =
        GAMES.find((game) => game.type === play.gameType)?.PlaySummary ?? PlayFallbackSummary;
    return (
        <li className="flex items-baseline gap-3">
            <time
                dateTime={play.startedAt.toISOString()}
                className="w-12 shrink-0 text-sm tabular-nums text-muted-foreground"
            >
                {timeOfDay(play.startedAt, locale)}
            </time>
            <Summary play={play} />
        </li>
    );
}
