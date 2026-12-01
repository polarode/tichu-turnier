import { Link } from '@tanstack/react-router';
import { formatPoints } from '@tichu/rules/game-grid.tsx';
import { Badge } from '@tichu/ui/badge.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';

import type { ListedPlay } from '@/domain/play.domain.ts';
import type { TichuMatchPlayDetails } from '@/domain/tichu-game.domain.ts';
import type { Side } from '@/domain/tichu-match.domain.ts';
import { leadingSide } from '@/features/games/tichu/match-progress.ts';
import { MATCH_STATUS_BADGE } from '@/features/games/tichu/match-status.ts';
import { isLineUpSeat, teamOfSeat } from '@/features/games/tichu/seats.ts';
import {
    type NamedSeat,
    ParticipantNames,
} from '@/features/plays/components/participant-names.component.tsx';
import { PlayCardFrame } from '@/features/plays/components/play-card.component.tsx';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';
import { MatchStatus } from '@/vocabulary/match-status.enum.ts';

/**
 * The card of a Tichu Match in the Circle's lists, a link to its progress. Row 1: the time of its last
 * activity, its status, its target and the Game Type's chip. Row 2: the totals, with the winner bold on
 * a Won Match and the leader bold on a Running one; a Draw or an abandoned Match shows both plain. Row 3:
 * the names of the two Sides (seats 0–3) and the number of Games.
 */
export function TichuMatchCard({
    play,
    slug,
    details,
}: {
    play: ListedPlay;
    slug: string;
    details: TichuMatchPlayDetails;
}) {
    const { t } = useI18n();
    const status = MATCH_STATUS_BADGE[details.status];
    const emphasised = emphasisedSide(details);
    const sides: [NamedSeat[], NamedSeat[]] = [sideSeats(play, 0), sideSeats(play, 1)];
    const gameCount =
        details.gameCount === 1
            ? t('tichu.match.gameCountOne')
            : fillPlaceholders(t('tichu.match.gameCountMany'), {
                  count: String(details.gameCount),
              });

    return (
        <Link
            to="/c/$slug/tichu/match/$playId"
            params={{ slug, playId: play.playId }}
            className="block rounded-md outline-none focus-visible:ring-2 focus-visible:ring-ring"
        >
            <PlayCardFrame
                at={play.lastActivityAt}
                title={fillPlaceholders(t('tichu.match.targetLine'), {
                    target: String(details.target),
                })}
                chips={
                    <Badge variant={status.variant} size="sm">
                        {t(status.label)}
                    </Badge>
                }
                gameName={t('games.tichu.name')}
            >
                <div className="mt-1 grid grid-cols-[1fr_auto_1fr] items-center gap-2">
                    <span className={cn('text-right text-base', totalClass(emphasised, 0))}>
                        {formatPoints(details.totals[0])}
                    </span>
                    <span className="text-muted-foreground">:</span>
                    <span className={cn('text-left text-base', totalClass(emphasised, 1))}>
                        {formatPoints(details.totals[1])}
                    </span>
                </div>
                <div className="mt-1 flex items-start gap-2 text-muted-foreground">
                    <div className="grid min-w-0 flex-1 grid-cols-[1fr_auto_1fr] items-start gap-2">
                        <ParticipantNames seats={sides[0]} className="text-right leading-snug" />
                        <span>{t('tichu.play.vs')}</span>
                        <ParticipantNames seats={sides[1]} className="text-left leading-snug" />
                    </div>
                    <span className="shrink-0 whitespace-nowrap">{gameCount}</span>
                </div>
            </PlayCardFrame>
        </Link>
    );
}

/** The Side to show bold: the winner of a Won Match, the leader of a Running one, none otherwise. */
function emphasisedSide(details: TichuMatchPlayDetails): Side | null {
    if (details.status === MatchStatus.WON) return details.winningSide;
    if (details.status === MatchStatus.RUNNING) return leadingSide(details.totals);
    return null;
}

function totalClass(emphasised: Side | null, side: Side): string {
    return emphasised === side ? 'font-bold' : 'font-normal';
}

/** The seats of one Side from the Play's seats 0–3 (a substitute from seat 4 on is not named), in seat order. */
function sideSeats(play: ListedPlay, side: Side): NamedSeat[] {
    return play.participants
        .filter((item) => isLineUpSeat(item.seat) && teamOfSeat(item.seat) === side)
        .sort((a, b) => a.seat - b.seat);
}
