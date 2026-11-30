import { formatPoints } from '@tichu/rules/game-grid.tsx';
import { Badge } from '@tichu/ui/badge.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';

import type { PlaySeat, RecentPlay } from '@/domain/play.domain.ts';
import type { TichuPlaySeatDetails } from '@/domain/tichu-game.domain.ts';
import { teamOfSeat } from '@/features/games/tichu/seats.ts';
import { GenericPlayCard } from '@/features/plays/components/generic-play-card.component.tsx';
import {
    type NamedSeat,
    ParticipantNames,
} from '@/features/plays/components/participant-names.component.tsx';
import { PlayCardFrame } from '@/features/plays/components/play-card.component.tsx';
import { tichuPlayDetailsFrom } from '@/tichu-games-api/mappers/tichu-play-details.mapper.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** How a team's score reads against the other team's: won, lost, or neither on a tie. */
type Outcome = 'won' | 'lost' | 'tie';

/** The winner's score is bold and green; the loser's and a tie's are regular weight, so the colour is not the only signal. */
const OUTCOME_CLASS: Record<Outcome, string> = {
    won: 'font-bold text-success',
    lost: 'font-normal text-destructive',
    tie: 'font-normal text-foreground',
};

/** One seat as the card shows it: its name and what the seat did in the Play. */
interface SeatLine {
    seat: number;
    participant: PlaySeat['participant'];
    /** Set when the seat called Tichu: whether it finished first. */
    call: { grand: boolean; made: boolean } | null;
    bombs: number;
}

/**
 * The compact card of a Tichu Play: the time, the double win and Beschiss chips and the Tichu chip,
 * the two scores around a colon with the winner marked, then each team's seats with their calls and
 * bombs. A Play whose details cannot be read shows the generic card.
 */
export function TichuPlayCard({ play }: { play: RecentPlay }) {
    const { t } = useI18n();
    const details = tichuPlayDetailsFrom(play.details);
    if (details === null) return <GenericPlayCard play={play} gameName={t('games.tichu.name')} />;
    const seats = seatLinesOf(play, details.seats);
    if (seats === null) return <GenericPlayCard play={play} gameName={t('games.tichu.name')} />;

    const [outcomeFirst, outcomeSecond] = outcomesOf(details.teamScores);
    const teamOf = (team: 0 | 1): NamedSeat[] =>
        seats.filter((line) => teamOfSeat(line.seat) === team).map(withAdornments);

    return (
        <PlayCardFrame
            play={play}
            gameName={t('games.tichu.name')}
            chips={
                <>
                    {details.doubleWin ? (
                        <Badge variant="success" size="sm">
                            {t('tichu.play.doubleWin')}
                        </Badge>
                    ) : null}
                    {details.beschiss ? (
                        <Badge variant="destructive" size="sm">
                            {t('tichu.play.beschiss')}
                        </Badge>
                    ) : null}
                </>
            }
        >
            <div className="mt-1 grid grid-cols-[1fr_auto_1fr] items-center gap-2">
                <span
                    data-outcome={outcomeFirst}
                    className={cn('text-right text-base', OUTCOME_CLASS[outcomeFirst])}
                >
                    {formatPoints(details.teamScores[0])}
                </span>
                <span className="text-muted-foreground">:</span>
                <span
                    data-outcome={outcomeSecond}
                    className={cn('text-left text-base', OUTCOME_CLASS[outcomeSecond])}
                >
                    {formatPoints(details.teamScores[1])}
                </span>
            </div>
            <div className="mt-1 grid grid-cols-[1fr_auto_1fr] items-start gap-2 text-muted-foreground">
                <ParticipantNames seats={teamOf(0)} className="text-right leading-snug" />
                <span>{t('tichu.play.vs')}</span>
                <ParticipantNames seats={teamOf(1)} className="text-left leading-snug" />
            </div>
        </PlayCardFrame>
    );
}

/** Each seat's line in seat order, or null while a seat has no Participant. */
function seatLinesOf(play: RecentPlay, seats: TichuPlaySeatDetails[] | null): SeatLine[] | null {
    const lines: SeatLine[] = [];
    for (const seat of [0, 1, 2, 3]) {
        const participant = play.participants.find((item) => item.seat === seat);
        if (participant === undefined) return null;
        lines.push(
            lineOf(
                participant,
                seats?.find((item) => item.seat === seat),
            ),
        );
    }
    return lines;
}

function lineOf(seat: PlaySeat, detail: TichuPlaySeatDetails | undefined): SeatLine {
    return {
        seat: seat.seat,
        participant: seat.participant,
        call:
            detail !== undefined && detail.call !== 'NONE'
                ? { grand: detail.call === 'GRAND', made: detail.position === 1 }
                : null,
        bombs: detail?.bombs ?? 0,
    };
}

/** The call badge and the bombs that follow a name. */
function withAdornments(line: SeatLine): NamedSeat {
    return {
        seat: line.seat,
        participant: line.participant,
        adornment: (
            <>
                {line.call !== null ? <CallBadge call={line.call} /> : null}
                {line.bombs > 0 ? <Bombs count={line.bombs} /> : null}
            </>
        ),
    };
}

function outcomesOf([first, second]: [number, number]): [Outcome, Outcome] {
    if (first === second) return ['tie', 'tie'];
    return first > second ? ['won', 'lost'] : ['lost', 'won'];
}

/** "T✓" or "GT✗", labelled with what was called and whether it was made. */
function CallBadge({ call }: { call: { grand: boolean; made: boolean } }) {
    const { t } = useI18n();
    const label = t(call.grand ? 'tichu.play.call.grand' : 'tichu.play.call.small');
    const description = t(
        call.grand
            ? call.made
                ? 'tichu.play.call.grandMade'
                : 'tichu.play.call.grandFailed'
            : call.made
              ? 'tichu.play.call.smallMade'
              : 'tichu.play.call.smallFailed',
    );
    return (
        <Badge
            variant={call.made ? 'success' : 'destructive'}
            size="sm"
            role="img"
            aria-label={description}
            className="ml-1 font-semibold"
        >
            {label}
            {call.made ? '✓' : '✗'}
        </Badge>
    );
}

/** One 💣 per bomb, labelled with the count. */
function Bombs({ count }: { count: number }) {
    const { t } = useI18n();
    const label = fillPlaceholders(t(count === 1 ? 'tichu.play.bomb' : 'tichu.play.bombs'), {
        count: String(count),
    });
    return (
        <span role="img" aria-label={label} className="ml-1 text-[10px]">
            {'💣'.repeat(count)}
        </span>
    );
}
