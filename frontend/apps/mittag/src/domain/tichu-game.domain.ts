import type { TichuCall } from '@tichu/rules/game-form.model.ts';

import type { Participant } from '@/domain/play.domain.ts';
import type { Side } from '@/domain/tichu-match.domain.ts';
import type { MatchStatus } from '@/vocabulary/match-status.enum.ts';

/**
 * A Standalone Tichu Game as the table enters it: who sits where, with what finish position,
 * Tichu call and bomb count, and the team base scores. The server scores it (ADR 0004 in
 * turnier, docs/adr/0004-game-results-derived-from-raw-player-facts.md; mittag scores with
 * `tichu-core`), so the input carries raw facts only.
 */

/** A seat as the table enters it: the same raw facts a recorded seat keeps. */
export type TichuSeatInput = TichuGameSeat;

export interface TichuTeamInput {
    baseScore: number;
    seats: readonly [TichuSeatInput, TichuSeatInput];
}

/** One seat of a recent Tichu Play: its finish position (1 = first, null when the seat has none), its call and bombs. */
export interface TichuPlaySeatDetails {
    seat: number;
    position: number | null;
    call: TichuCall;
    bombs: number;
}

/**
 * What a recent Standalone Tichu Game's card reads from its Play's details. `seats` is null when the
 * Play was recorded before the seat details existed, or when they cannot be read; the card then
 * shows the scores alone.
 */
export interface TichuStandalonePlayDetails {
    kind: 'standalone';
    /** Each team's final score, in team order. */
    teamScores: [number, number];
    beschiss: boolean;
    doubleWin: boolean;
    seats: TichuPlaySeatDetails[] | null;
}

/**
 * What a recent Tichu Match's card reads from its Play's details: the target, the status, the winning
 * Side once Won, the per-Side totals (Side index 0 and 1) and how many Games the Match has so far.
 */
export interface TichuMatchPlayDetails {
    kind: 'match';
    target: number;
    status: MatchStatus;
    winningSide: Side | null;
    totals: [number, number];
    gameCount: number;
}

/** The Tichu details of a recent Play: one Standalone Game, or a Match. Told apart by `kind`. */
export type TichuPlayDetails = TichuStandalonePlayDetails | TichuMatchPlayDetails;

export interface TichuGameInput {
    beschiss: boolean;
    teams: readonly [TichuTeamInput, TichuTeamInput];
}

/** One seat of a recorded Game: the Participant, the finish position, the call and the bombs. */
export interface TichuGameSeat {
    participant: Participant;
    position: number | null;
    call: TichuCall;
    bombs: number;
}

export interface TichuGameTeam {
    baseScore: number;
    score: number;
    seats: readonly [TichuGameSeat, TichuGameSeat];
}

/** A recorded Standalone Tichu Game: its Play id, when it started and the scored teams. */
export interface TichuGame {
    playId: string;
    startedAt: Date;
    beschiss: boolean;
    teams: readonly [TichuGameTeam, TichuGameTeam];
}
