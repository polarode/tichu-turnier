import { Badge } from '@tichu/ui/badge.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@tichu/ui/table.tsx';
import { Crown } from 'lucide-react';

import type { Participant } from '@/domain/play.domain.ts';
import type {
    RebelPrincessPlay,
    RebelPrincessStanding,
} from '@/domain/rebel-princess-play.domain.ts';
import { ParticipantName } from '@/features/plays/components/participant-names.component.tsx';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** One seat of the Play as a row: who sat there and its standing, null until it sat a Round. */
interface StandingRow {
    seat: number;
    participant: Participant;
    standing: RebelPrincessStanding | null;
}

/**
 * The table's rows: the ranked seats first, fewest Proposals per Round first, then the seats that sat
 * no Round, in seat order.
 */
function standingRows(play: RebelPrincessPlay): StandingRow[] {
    return play.participants
        .map((entry) => ({
            seat: entry.seat,
            participant: entry.participant,
            standing: play.standings.find((standing) => standing.seat === entry.seat) ?? null,
        }))
        .sort((a, b) => {
            if (a.standing === null || b.standing === null) {
                return Number(a.standing === null) - Number(b.standing === null) || a.seat - b.seat;
            }
            return a.standing.average - b.standing.average || a.seat - b.seat;
        });
}

/** An average as the table prints it, so the marker beside a figure and the figure agree. */
function printedAverage(average: number): number {
    return Math.round(average * 10) / 10;
}

/**
 * The Play's standings as a small table — rank, seat, total and average on aligned columns — so the
 * whole Play is read at a glance instead of one row per seat. The lead is marked with a crown, a tint
 * and a bold average, never with colour alone, and covers every seat that shares the best average as
 * printed. A seat that sat no Round keeps its rank order but reads "–".
 */
export function PlayStandingsTable({ play }: { play: RebelPrincessPlay }) {
    const { t, locale } = useI18n();
    const rows = standingRows(play);
    const firstRanked = rows.find((row) => row.standing !== null)?.standing ?? null;
    const best = firstRanked === null ? null : printedAverage(firstRanked.average);

    return (
        <div className="overflow-hidden rounded-md border border-border bg-card">
            <Table aria-label={t('rebelPrincess.progress.standings')} className="text-sm">
                <TableHeader>
                    <TableRow className="hover:bg-transparent">
                        <TableHead className="h-8 w-10 pl-3 text-xs text-muted-foreground">
                            {t('rebelPrincess.progress.columnRank')}
                        </TableHead>
                        <TableHead className="h-8 text-xs text-muted-foreground">
                            {t('rebelPrincess.progress.columnPlayer')}
                        </TableHead>
                        <TableHead className="h-8 text-right text-xs text-muted-foreground">
                            {t('rebelPrincess.progress.columnTotal')}
                        </TableHead>
                        <TableHead className="h-8 pr-3 text-right text-xs text-muted-foreground">
                            {t('rebelPrincess.progress.columnAverage')}
                        </TableHead>
                    </TableRow>
                </TableHeader>
                <TableBody>
                    {rows.map(({ seat, participant, standing }, index) => {
                        const leads =
                            standing !== null &&
                            best !== null &&
                            printedAverage(standing.average) === best;
                        return (
                            <TableRow key={seat} className={cn(leads && 'bg-secondary/40')}>
                                <TableCell className="py-1.5 pl-3 text-xs text-muted-foreground tabular-nums">
                                    {index + 1}
                                </TableCell>
                                <TableCell className="py-1.5">
                                    <span className="flex items-center gap-1.5">
                                        {leads ? (
                                            <Crown
                                                role="img"
                                                aria-label={t('rebelPrincess.progress.leading')}
                                                className="size-3.5 shrink-0 text-suit-star"
                                            />
                                        ) : null}
                                        <span
                                            className={cn(
                                                'truncate',
                                                leads ? 'font-semibold' : 'text-muted-foreground',
                                            )}
                                        >
                                            <ParticipantName participant={participant} />
                                        </span>
                                        {participant.kind === 'guest' ? (
                                            <Badge variant="muted" size="sm">
                                                {t('players.guestLabel')}
                                            </Badge>
                                        ) : null}
                                    </span>
                                </TableCell>
                                <TableCell className="py-1.5 text-right text-muted-foreground tabular-nums">
                                    {standing === null ? '–' : String(standing.total)}
                                </TableCell>
                                <TableCell className="py-1.5 pr-3 text-right font-semibold tabular-nums">
                                    {standing === null
                                        ? '–'
                                        : standing.average.toLocaleString(locale, {
                                              minimumFractionDigits: 1,
                                              maximumFractionDigits: 1,
                                          })}
                                </TableCell>
                            </TableRow>
                        );
                    })}
                </TableBody>
            </Table>
        </div>
    );
}
