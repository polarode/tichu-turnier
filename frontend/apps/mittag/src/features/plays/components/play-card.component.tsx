import { Badge } from '@tichu/ui/badge.tsx';
import type { ReactNode } from 'react';

import { timeOfDay } from '@/features/plays/time-of-day.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The frame of every recent Play and of a Tichu Match's Game: a small card whose header holds,
 * on the left, an optional title and the time of day and, on the right, the status chips followed
 * by the Game Type's name as the rightmost chip (omitted when no `gameName` is given); then the
 * card's own rows. `at` is the time shown: a Play's last activity, or a Game's recording.
 */
export function PlayCardFrame({
    at,
    gameName,
    title,
    chips,
    children,
}: {
    at: Date;
    gameName?: string;
    /** Shown before the time, such as "Game 2" or "Match to 500". */
    title?: ReactNode;
    chips?: ReactNode;
    children: ReactNode;
}) {
    const { locale } = useI18n();
    return (
        <article className="rounded-md border border-border bg-card px-3 py-2 text-xs tabular-nums text-card-foreground sm:text-sm">
            <header className="flex items-center justify-between gap-2 text-muted-foreground">
                <span className="flex min-w-0 items-center gap-2">
                    {title !== undefined ? (
                        <span className="font-semibold text-card-foreground">{title}</span>
                    ) : null}
                    <time dateTime={at.toISOString()}>{timeOfDay(at, locale)}</time>
                </span>
                <span className="flex flex-wrap items-center justify-end gap-1">
                    {chips}
                    {gameName !== undefined ? (
                        <Badge variant="secondary" size="sm">
                            {gameName}
                        </Badge>
                    ) : null}
                </span>
            </header>
            {children}
        </article>
    );
}
