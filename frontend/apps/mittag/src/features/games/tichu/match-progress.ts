import type { Side, TichuMatch } from '@/domain/tichu-match.domain.ts';
import { type DraftSeats, toDraftSeats } from '@/features/games/tichu/tichu-draft.ts';
import type { Seats } from '@/features/games/tichu/seats.ts';

/** How far a Side's total is toward the target, as a whole percent clamped to 0–100. */
export function targetProgress(total: number, target: number): number {
    if (total < 0) return 0;
    if (total >= target) return 100;
    return Math.round((total / target) * 100);
}

/** The Side ahead on points (a Side index), or null while the totals are equal. */
export function leadingSide(totals: readonly [number, number]): Side | null {
    if (totals[0] === totals[1]) return null;
    return totals[0] > totals[1] ? 0 : 1;
}

/**
 * The line-up the table sits in now: the seats of the latest recorded Game (the highest number),
 * or the Match's start line-up before the first Game. Seats are in seat order.
 */
export function currentLineUp(match: TichuMatch): Seats {
    if (match.games.length === 0) {
        return seatsBy(match.lineUp);
    }
    const latest = match.games.reduce((a, b) => (b.number > a.number ? b : a));
    const [team0, team1] = latest.teams;
    return [
        team0.seats[0].participant,
        team0.seats[1].participant,
        team1.seats[0].participant,
        team1.seats[1].participant,
    ];
}

/** The seats the next Game of the Match starts with, as the draft keeps them. */
export function nextGameSeats(match: TichuMatch): DraftSeats {
    return toDraftSeats(currentLineUp(match));
}

function seatsBy(lineUp: TichuMatch['lineUp']): Seats {
    const participantAt = (index: number) =>
        lineUp.find((seat) => seat.seat === index)?.participant ?? null;
    return [participantAt(0), participantAt(1), participantAt(2), participantAt(3)];
}
