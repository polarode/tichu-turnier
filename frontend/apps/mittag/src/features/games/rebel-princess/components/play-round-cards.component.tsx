import { Link } from '@tanstack/react-router';
import { Badge } from '@tichu/ui/badge.tsx';
import { Crown } from 'lucide-react';

import { participantOfSeat } from '@/domain/play.domain.ts';
import type { RebelPrincessPlay } from '@/domain/rebel-princess-play.domain.ts';
import {
    princessLabelKey,
    roundCardNameKey,
} from '@/features/games/rebel-princess/rebel-princess-names.ts';
import { PlayCardFrame } from '@/features/plays/components/play-card.component.tsx';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The Play's Rounds as cards, newest first and two columns from `sm` up: each card carries its Round
 * number and time, the Round Card's name as a chip with a Beschiss chip when the Round was flagged, every
 * seat's Proposals in seat order and the crown of the seat that played a Princess. While the Play runs,
 * each card also offers to correct or delete its Round.
 */
export function PlayRoundCards({
    slug,
    playId,
    play,
    running,
    onDeleteRound,
}: {
    slug: string;
    playId: string;
    play: RebelPrincessPlay;
    /** Whether the Rounds can still be corrected or deleted. */
    running: boolean;
    onDeleteRound: (number: number) => void;
}) {
    const { t } = useI18n();
    const newestFirst = [...play.rounds].reverse();

    if (newestFirst.length === 0) {
        return (
            <p className="rounded-md border border-dashed border-border px-4 py-8 text-center text-sm text-muted-foreground">
                {t('rebelPrincess.progress.noRound')}
            </p>
        );
    }

    return (
        <ul aria-label={t('rebelPrincess.progress.rounds')} className="grid gap-3 sm:grid-cols-2">
            {newestFirst.map((round) => (
                <li key={round.number}>
                    <PlayCardFrame
                        at={round.recordedAt}
                        title={fillPlaceholders(t('rebelPrincess.progress.roundNumber'), {
                            number: String(round.number),
                        })}
                        chips={
                            <>
                                <Badge variant="outline" size="sm">
                                    {t(roundCardNameKey(round.card))}
                                </Badge>
                                {round.beschiss ? (
                                    <Badge variant="destructive" size="sm">
                                        {t('rebelPrincess.beschiss')}
                                    </Badge>
                                ) : null}
                            </>
                        }
                    >
                        <ul className="mt-1.5 grid grid-cols-2 gap-x-3 gap-y-1">
                            {round.seats.map((entry) => (
                                <li
                                    key={entry.seat}
                                    className="flex items-baseline justify-between gap-2"
                                >
                                    <span className="min-w-0 truncate text-muted-foreground">
                                        {participantOfSeat(play, entry.seat)?.name ?? ''}
                                    </span>
                                    <span className="flex items-center gap-1 font-semibold tabular-nums">
                                        {entry.proposals}
                                        {entry.princess !== null ? (
                                            <Crown
                                                role="img"
                                                aria-label={t(princessLabelKey(entry.princess))}
                                                className="size-3 text-suit-star"
                                            />
                                        ) : null}
                                    </span>
                                </li>
                            ))}
                        </ul>
                        {running ? (
                            <div className="mt-2 flex gap-3">
                                <Link
                                    to="/c/$slug/rebel-princess/$playId/round/$number"
                                    params={{ slug, playId, number: String(round.number) }}
                                    className="text-xs font-medium text-primary underline-offset-4 hover:underline"
                                >
                                    {t('rebelPrincess.progress.correctRound')}
                                </Link>
                                <button
                                    type="button"
                                    onClick={() => onDeleteRound(round.number)}
                                    className="text-xs font-medium text-destructive underline-offset-4 hover:underline"
                                >
                                    {t('rebelPrincess.progress.deleteRound')}
                                </button>
                            </div>
                        ) : null}
                    </PlayCardFrame>
                </li>
            ))}
        </ul>
    );
}
