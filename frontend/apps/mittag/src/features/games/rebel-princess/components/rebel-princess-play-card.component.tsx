import { Link } from '@tanstack/react-router';
import { Badge } from '@tichu/ui/badge.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';

import type { ListedPlay } from '@/domain/play.domain.ts';
import type { RebelPrincessPlayDetails } from '@/domain/rebel-princess-play.domain.ts';
import { PLAY_STATUS_BADGE } from '@/features/games/rebel-princess/play-status.ts';
import { GenericPlayCard } from '@/features/plays/components/generic-play-card.component.tsx';
import { ParticipantName } from '@/features/plays/components/participant-names.component.tsx';
import { PlayCardFrame } from '@/features/plays/components/play-card.component.tsx';
import { rebelPrincessPlayDetailsFrom } from '@/rebel-princess-api/mappers/rebel-princess-play-details.mapper.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The compact card of a Rebel Princess Play in the Circle's lists, a link to its progress. The header holds
 * the time of its last activity, its status and the Game Type's chip; then the participants in seat order,
 * each with its total, and the Round count. On a finished Play each winner's name and total are bold; a
 * running or abandoned Play keeps every total plain. A Play whose details cannot be read shows the generic card.
 */
export function RebelPrincessPlayCard({ play, slug }: { play: ListedPlay; slug: string }) {
    const { t } = useI18n();
    const details = rebelPrincessPlayDetailsFrom(play.details);
    if (details === null)
        return <GenericPlayCard play={play} gameName={t('games.rebelPrincess.name')} />;

    const status = PLAY_STATUS_BADGE[details.status];
    const roundCount =
        details.roundCount === 1
            ? t('rebelPrincess.play.roundCountOne')
            : fillPlaceholders(t('rebelPrincess.play.roundCountMany'), {
                  count: String(details.roundCount),
              });
    const seats = [...play.participants].sort((a, b) => a.seat - b.seat);

    return (
        <Link
            to="/c/$slug/rebel-princess/$playId"
            params={{ slug, playId: play.playId }}
            className="block rounded-md outline-none focus-visible:ring-2 focus-visible:ring-ring"
        >
            <PlayCardFrame
                at={play.lastActivityAt}
                chips={
                    <Badge variant={status.variant} size="sm">
                        {t(status.label)}
                    </Badge>
                }
                gameName={t('games.rebelPrincess.name')}
            >
                <div className="mt-1 flex items-start gap-2 text-muted-foreground">
                    <div className="flex min-w-0 flex-1 flex-wrap items-center gap-x-1.5 gap-y-1 leading-snug">
                        {seats.map((seat, index) => {
                            const winner = isWinner(details, seat.seat);
                            return (
                                <span key={seat.seat} className="flex items-center gap-1">
                                    {index > 0 ? <span aria-hidden="true">{'·'}</span> : null}
                                    <span
                                        data-winner={winner || undefined}
                                        className={cn(
                                            'flex items-center gap-1',
                                            winner
                                                ? 'font-bold text-card-foreground'
                                                : 'font-normal',
                                        )}
                                    >
                                        <ParticipantName participant={seat.participant} />
                                        <span>{totalOf(details, seat.seat)}</span>
                                    </span>
                                </span>
                            );
                        })}
                    </div>
                    <span className="shrink-0 whitespace-nowrap">{roundCount}</span>
                </div>
            </PlayCardFrame>
        </Link>
    );
}

/** A seat wins only in a finished Play, whatever winner seats a Play carries otherwise. */
function isWinner(details: RebelPrincessPlayDetails, seat: number): boolean {
    return details.status === 'FINISHED' && details.winnerSeats.includes(seat);
}

/** What the seat's Proposals add up to; a seat that sat in no Round counts as 0, so the line-up stays whole. */
function totalOf(details: RebelPrincessPlayDetails, seat: number): number {
    return details.standings.find((entry) => entry.seat === seat)?.total ?? 0;
}
