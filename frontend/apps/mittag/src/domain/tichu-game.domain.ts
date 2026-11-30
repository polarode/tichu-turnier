import type { TichuCall } from '@tichu/rules/game-form.model.ts';

import type { Participant } from '@/domain/play.domain.ts';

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
 * What the compact Tichu card reads from a recent Play's details. `seats` is null when the Play was
 * recorded before the seat details existed, or when they cannot be read; the card then shows the
 * scores alone.
 */
export interface TichuPlayDetails {
    /** Each team's final score, in team order. */
    teamScores: [number, number];
    beschiss: boolean;
    doubleWin: boolean;
    seats: TichuPlaySeatDetails[] | null;
}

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
