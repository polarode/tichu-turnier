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

/** The participant in the given seat, or undefined when the Play or Round has nobody there. */
export function participantOfSeat(
    play: { participants: readonly PlaySeat[] },
    seat: number,
): Participant | undefined {
    return play.participants.find((entry) => entry.seat === seat)?.participant;
}

/**
 * The latest Play of one Game Type in a Circle, with its participants in seat order. `lastActivityAt`
 * is the last change to the Play (its last Game, or its start before any Game).
 */
export interface LatestPlay {
    playId: string;
    startedAt: Date;
    lastActivityAt: Date;
    participants: PlaySeat[];
}

/**
 * A Play listed on a Circle's home, of any Game Type. `details` is the Game Type's payload as the server
 * sent it; the Game Type's mapper reads the fields it needs (for Tichu, `tichuPlayDetailsFrom`).
 * `lastActivityAt` is the time the Play is listed and grouped by.
 */
export interface ListedPlay {
    playId: string;
    gameType: GameType;
    startedAt: Date;
    lastActivityAt: Date;
    participants: PlaySeat[];
    details: unknown;
}
