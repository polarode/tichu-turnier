import { formatPoints } from '@tichu/rules/game-grid.tsx';
import { Badge } from '@tichu/ui/badge.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';
import { teamTone } from '@tichu/ui/team-tone.ts';

import type { Side, TichuMatch } from '@/domain/tichu-match.domain.ts';
import { teamNames } from '@/features/games/tichu/team-names.ts';
import {
    currentLineUp,
    leadingSide,
    targetProgress,
} from '@/features/games/tichu/match-progress.ts';
import type { Seats } from '@/features/games/tichu/seats.ts';
import type { I18n } from '@/shared/i18n/i18n.context.tsx';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** A Side's name from its current line-up: its two seats, "Anna & Bernd". */
export function sideLabel(t: I18n['t'], lineUp: Seats, side: Side): string {
    const first = lineUp[side * 2]?.name ?? '';
    const second = lineUp[side * 2 + 1]?.name ?? '';
    return teamNames(t, first, second);
}

/**
 * The two Sides of a Match, one row each: the Side's current line-up, its total, a bar toward the
 * Target and, for the leader, bold figures and a "Leading" chip (so the lead is not shown by colour
 * alone). Each row keeps its team tone.
 */
export function MatchSides({ match }: { match: TichuMatch }) {
    const { t } = useI18n();
    const lineUp = currentLineUp(match);
    const leader = leadingSide(match.totals);

    return (
        <ul className="flex flex-col gap-3">
            {([0, 1] as const).map((side) => {
                const tone = teamTone(side);
                const label = sideLabel(t, lineUp, side);
                const total = match.totals[side];
                const percent = targetProgress(total, match.target);
                const leads = leader === side;
                return (
                    <li
                        key={side}
                        className={cn('flex flex-col gap-2 rounded-md border p-4', tone.tile)}
                    >
                        <span className={cn('min-w-0 break-words font-semibold', tone.text)}>
                            {label}
                        </span>
                        <div className="flex flex-wrap items-baseline justify-between gap-2">
                            <span
                                className={cn(
                                    'text-3xl tabular-nums',
                                    leads ? 'font-bold' : 'font-normal',
                                )}
                            >
                                {formatPoints(total)}
                            </span>
                            {leads ? (
                                <Badge variant="secondary" size="sm">
                                    {t('tichu.match.leads')}
                                </Badge>
                            ) : null}
                        </div>
                        <div
                            role="progressbar"
                            aria-label={label}
                            aria-valuemin={0}
                            aria-valuemax={100}
                            aria-valuenow={percent}
                            className="h-2 overflow-hidden rounded-full bg-muted"
                        >
                            <div
                                className={cn('h-full rounded-full transition-[width]', tone.dot)}
                                style={{ width: `${percent}%` }}
                            />
                        </div>
                    </li>
                );
            })}
        </ul>
    );
}
