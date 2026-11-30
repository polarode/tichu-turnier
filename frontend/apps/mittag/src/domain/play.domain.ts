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

/** One seat of a Play: the seat number (0-based, in table order) and who sat in it. */
export interface PlaySeat {
    seat: number;
    participant: Participant;
}

/** The latest Play of one Game Type in a Circle, with its participants in seat order. */
export interface LatestPlay {
    playId: string;
    startedAt: Date;
    participants: PlaySeat[];
}

/**
 * One of the most recent Plays of a Circle, of any Game Type. `details` is the Game Type's payload
 * as the server sent it; the Game Type's mapper reads the fields it needs (for Tichu,
 * `tichuPlayDetailsFrom`).
 */
export interface RecentPlay {
    playId: string;
    gameType: GameType;
    startedAt: Date;
    participants: PlaySeat[];
    details: unknown;
}
