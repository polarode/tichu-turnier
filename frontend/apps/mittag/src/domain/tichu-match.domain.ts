import type { Participant, PlaySeat } from '@/domain/play.domain.ts';
import type { TichuGameTeam } from '@/domain/tichu-game.domain.ts';
import type { MatchStatus } from '@/vocabulary/match-status.enum.ts';

/**
 * One of a Match's two Sides, as its index: Side index 0 = seats 0–1 (shown as Side 1), 1 = seats
 * 2–3 (Side 2). Totals, the winner and the line-up halves are all indexed this way.
 */
export type Side = 0 | 1;

/**
 * One Game recorded into a Match: its number in the Match, when it was recorded, whether it was a
 * Beschiss, whether a team won a double win, and the scored teams.
 */
export interface TichuMatchGame {
    number: number;
    recordedAt: Date;
    beschiss: boolean;
    doubleWin: boolean;
    teams: readonly [TichuGameTeam, TichuGameTeam];
}

/**
 * A Tichu Match as the Circle sees it: the target, its status, the per-Side totals, the start line-up
 * (seats 0 to 3 in seat order) and the Games recorded into it. `winningSide` (a Side index) is set only when the
 * Match is WON; `tie` marks totals that are equal at or past the target, which leaves the Match running
 * until the table declares a Draw or plays another Game.
 */
export interface TichuMatch {
    playId: string;
    target: number;
    status: MatchStatus;
    winningSide: Side | null;
    totals: readonly [number, number];
    tie: boolean;
    startedAt: Date;
    lastActivityAt: Date;
    finishedAt: Date | null;
    lineUp: PlaySeat[];
    games: TichuMatchGame[];
}

/** What the table enters to start a Match: the target and the four seats, in seat order. */
export interface NewTichuMatch {
    target: number;
    seats: readonly [Participant, Participant, Participant, Participant];
}
