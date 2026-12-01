import { Badge, type BadgeProps } from '@tichu/ui/badge.tsx';
import { buttonVariants } from '@tichu/ui/button.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';
import { Link } from '@tanstack/react-router';

import type {
    RebelPrincessPlay,
    RebelPrincessPlayStatus,
    RebelPrincessStanding,
} from '@/domain/rebel-princess-play.domain.ts';
import { CircleGate } from '@/features/circles/components/circle-gate.component.tsx';
import { ROUND_CARD_NAMES } from '@/features/games/rebel-princess/rebel-princess-names.ts';
import { useRebelPrincessPlayQuery } from '@/features/games/rebel-princess/hooks/rebel-princess-play-queries.hook.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** The badge tone of each Play status. */
const STATUS_BADGE: Record<RebelPrincessPlayStatus, BadgeProps['variant']> = {
    RUNNING: 'secondary',
    FINISHED: 'success',
    ABANDONED: 'muted',
};

/** The progress screen of a Rebel Princess Play: its Round count, its standings and its Rounds. Gated like the Circle home. */
export function RebelPrincessProgressScreen({ slug, playId }: { slug: string; playId: string }) {
    return (
        <CircleGate slug={slug}>
            {() => <RebelPrincessProgressStep slug={slug} playId={playId} />}
        </CircleGate>
    );
}

function RebelPrincessProgressStep({ slug, playId }: { slug: string; playId: string }) {
    const { t } = useI18n();
    const play = useRebelPrincessPlayQuery(slug, playId);

    if (play.isPending) return <p className="text-muted-foreground">{t('common.loading')}</p>;
    if (play.isError) {
        return (
            <p role="alert" className="text-sm text-destructive">
                {localizedErrorMessage(play.error, t)}
            </p>
        );
    }

    return <PlayView slug={slug} play={play.data} />;
}

/** The standings' rows: ranked participants first, lowest average first; unranked ones follow in seat order. */
function standingRows(play: RebelPrincessPlay) {
    const rows = play.participants.map((seat) => {
        const standing: RebelPrincessStanding | null =
            play.standings.find((entry) => entry.seat === seat.seat) ?? null;
        return { seat: seat.seat, participant: seat.participant, standing };
    });
    return rows.sort((a, b) => {
        if (a.standing === null || b.standing === null) {
            return Number(a.standing === null) - Number(b.standing === null) || a.seat - b.seat;
        }
        return a.standing.average - b.standing.average || a.seat - b.seat;
    });
}

function PlayView({ slug, play }: { slug: string; play: RebelPrincessPlay }) {
    const { t, locale } = useI18n();
    const nameOfSeat = (seat: number) =>
        play.participants.find((entry) => entry.seat === seat)?.participant.name ?? '';
    const averageText = (average: number) =>
        average.toLocaleString(locale, { minimumFractionDigits: 1, maximumFractionDigits: 1 });
    // The Rounds come oldest first from the server; the screen lists the newest first.
    const roundsNewestFirst = [...play.rounds].reverse();

    return (
        <section className="flex flex-col gap-6">
            <header className="flex flex-wrap items-center gap-3">
                <h1 className="text-2xl font-semibold">
                    {fillPlaceholders(t('rebelPrincess.progress.roundCount'), {
                        count: String(play.rounds.length),
                    })}
                </h1>
                <Badge variant={STATUS_BADGE[play.status]}>
                    {t(`rebelPrincess.progress.status.${play.status}`)}
                </Badge>
                {play.status === 'RUNNING' ? (
                    <Link
                        to="/c/$slug/rebel-princess/$playId/round"
                        params={{ slug, playId: play.playId }}
                        className={cn(buttonVariants({ size: 'touch' }), 'w-fit')}
                    >
                        {t('rebelPrincess.progress.nextRound')}
                    </Link>
                ) : null}
            </header>

            <ol aria-label={t('rebelPrincess.progress.standings')} className="flex flex-col gap-2">
                {standingRows(play).map(({ seat, participant, standing }) => (
                    <li
                        key={seat}
                        className="flex flex-wrap items-center justify-between gap-2 rounded-md border p-3"
                    >
                        <span className="flex items-center gap-2 font-medium">
                            {participant.name}
                            {participant.kind === 'guest' ? (
                                <Badge variant="muted">{t('players.guestLabel')}</Badge>
                            ) : null}
                        </span>
                        {standing === null ? (
                            <span className="text-sm text-muted-foreground">
                                {t('rebelPrincess.progress.noRound')}
                            </span>
                        ) : (
                            <span className="flex gap-3 text-sm">
                                <span>
                                    {fillPlaceholders(t('rebelPrincess.progress.total'), {
                                        total: String(standing.total),
                                    })}
                                </span>
                                <span className="font-semibold">
                                    {fillPlaceholders(t('rebelPrincess.progress.average'), {
                                        average: averageText(standing.average),
                                    })}
                                </span>
                            </span>
                        )}
                    </li>
                ))}
            </ol>

            <ol aria-label={t('rebelPrincess.progress.rounds')} className="flex flex-col gap-2">
                {roundsNewestFirst.map((round) => (
                    <li key={round.number} className="flex flex-col gap-1 rounded-md border p-3">
                        <span className="font-medium">
                            {fillPlaceholders(t('rebelPrincess.progress.roundNumber'), {
                                number: String(round.number),
                            })}
                            {' · '}
                            {t(ROUND_CARD_NAMES[round.card])}
                        </span>
                        <span className="text-sm text-muted-foreground">
                            {round.seats
                                .map((seat) =>
                                    fillPlaceholders(t('rebelPrincess.progress.proposals'), {
                                        name: nameOfSeat(seat.seat),
                                        proposals: String(seat.proposals),
                                    }),
                                )
                                .join(' · ')}
                        </span>
                    </li>
                ))}
            </ol>
        </section>
    );
}
