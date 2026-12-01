import type { TichuCall } from '@tichu/rules/game-form.model.ts';
import { formatPoints } from '@tichu/rules/game-grid.tsx';
import { Badge } from '@tichu/ui/badge.tsx';
import { cn } from '@tichu/ui/lib/utils.ts';

import type { Participant } from '@/domain/play.domain.ts';
import { teamOfSeat } from '@/features/games/tichu/seats.ts';
import {
    type NamedSeat,
    ParticipantNames,
} from '@/features/plays/components/participant-names.component.tsx';
import { PlayCardFrame } from '@/features/plays/components/play-card.component.tsx';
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

/** One seat of a Tichu Game as the card shows it: its name, its call (null when none) and its bombs. */
export interface TichuCardSeat {
    seat: number;
    participant: Participant;
    /** Set when the seat called Tichu: whether it finished first. */
    call: { grand: boolean; made: boolean } | null;
    bombs: number;
}

/**
 * The call line of a seat: null when it called nothing, otherwise whether the call was Grand Tichu
 * and whether the seat finished first (the call succeeded).
 */
export function callLineOf(call: TichuCall, position: number | null): TichuCardSeat['call'] {
    return call === 'NONE' ? null : { grand: call === 'GRAND', made: position === 1 };
}

/** What the compact Tichu card shows of one Game: header, both scores, and the four seats in seat order. */
export interface TichuCardGame {
    /** The time in the header: a Play's start, or a Game's recording. */
    startedAt: Date;
    /** Shown before the time, such as "Game 2". */
    title?: string;
    /** The Game Type's chip on the right of the header; omitted when absent. */
    gameName?: string;
    teamScores: [number, number];
    doubleWin: boolean;
    beschiss: boolean;
    seats: TichuCardSeat[];
}

/**
 * The compact card of one Tichu Game: the header with the double win and Beschiss chips, the two
 * scores around a colon with the winner marked, then each team's seats with their calls and bombs.
 * Shared by the recent Plays on the Circle home and by the Games of a Match.
 */
export function TichuGameCard(game: TichuCardGame) {
    const { t } = useI18n();
    const [outcomeFirst, outcomeSecond] = outcomesOf(game.teamScores);
    const teamOf = (team: 0 | 1): NamedSeat[] =>
        game.seats.filter((line) => teamOfSeat(line.seat) === team).map(withAdornments);

    return (
        <PlayCardFrame
            startedAt={game.startedAt}
            gameName={game.gameName}
            title={game.title}
            chips={
                <>
                    {game.doubleWin ? (
                        <Badge variant="success" size="sm">
                            {t('tichu.play.doubleWin')}
                        </Badge>
                    ) : null}
                    {game.beschiss ? (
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
                    {formatPoints(game.teamScores[0])}
                </span>
                <span className="text-muted-foreground">:</span>
                <span
                    data-outcome={outcomeSecond}
                    className={cn('text-left text-base', OUTCOME_CLASS[outcomeSecond])}
                >
                    {formatPoints(game.teamScores[1])}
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

function withAdornments(line: TichuCardSeat): NamedSeat {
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
