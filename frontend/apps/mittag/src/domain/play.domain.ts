/**
 * A kind of game the app can record, such as Tichu. Each Game Type has its own rules and
 * words; the values are added with the Game Types themselves (M5 adds Tichu).
 */
export type GameType = string;

/**
 * Someone who takes part in a Play: a Player known to the app, or a Guest, a name typed
 * into a seat for that one Play only.
 */
export type Participant =
    | { kind: 'player'; playerId: string; name: string }
    | { kind: 'guest'; name: string };

/**
 * One recorded game of any Game Type, with who took part and when it started. Minimal on
 * purpose: M5 refines it against the real API.
 */
export interface Play {
    id: string;
    gameType: GameType;
    startedAt: Date;
    participants: Participant[];
}
