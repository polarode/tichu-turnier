import { Badge } from '@tichu/ui/badge.tsx';
import type { ReactNode } from 'react';

import type { RecentPlay } from '@/domain/play.domain.ts';
import { timeOfDay } from '@/features/plays/time-of-day.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The frame of every recent Play: a small card whose header holds the time of day on the left and,
 * on the right, the status chips followed by the Game Type's name as the rightmost chip; then the
 * card's own rows.
 */
export function PlayCardFrame({
    play,
    gameName,
    chips,
    children,
}: {
    play: RecentPlay;
    gameName: string;
    chips?: ReactNode;
    children: ReactNode;
}) {
    const { locale } = useI18n();
    return (
        <article className="rounded-md border border-border bg-card px-3 py-2 text-xs tabular-nums text-card-foreground sm:text-sm">
            <header className="flex items-center justify-between gap-2 text-muted-foreground">
                <time dateTime={play.startedAt.toISOString()}>
                    {timeOfDay(play.startedAt, locale)}
                </time>
                <span className="flex flex-wrap items-center justify-end gap-1">
                    {chips}
                    <Badge variant="secondary" size="sm">
                        {gameName}
                    </Badge>
                </span>
            </header>
            {children}
        </article>
    );
}
