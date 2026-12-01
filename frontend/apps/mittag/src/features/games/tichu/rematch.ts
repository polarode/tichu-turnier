import type { LatestPlay } from '@/domain/play.domain.ts';
import {
    type DraftSeat,
    type DraftSeats,
    toDraftSeats,
} from '@/features/games/tichu/tichu-draft.ts';

/** How long after its last activity the latest Tichu Play's line-up can be repeated with a Rematch. */
const REMATCH_WINDOW_MS = 2 * 60 * 60 * 1000;

/**
 * Whether a latest Play whose last activity was at `lastActivityAt` (its last Game, or its start) is
 * still within the Rematch window at `now`.
 */
export function isRematchOpen(lastActivityAt: Date, now: Date): boolean {
    return now.getTime() - lastActivityAt.getTime() <= REMATCH_WINDOW_MS;
}

/** The latest Play's line-up as the draft holds it: seats 0–3 by number, a Player by id, a Guest by name. */
export function rematchSeatsOf(play: LatestPlay): DraftSeats {
    const participantAt = (index: number) =>
        play.participants.find((seat) => seat.seat === index)?.participant ?? null;
    return toDraftSeats([participantAt(0), participantAt(1), participantAt(2), participantAt(3)]);
}

/** Whether two draft line-ups seat the same Player ids and Guest names in the same seats. */
export function isSameLineUp(a: DraftSeats, b: DraftSeats): boolean {
    return a.every((seat, index) => seatKey(seat) === seatKey(b[index] ?? null));
}

function seatKey(seat: DraftSeat): string {
    if (seat === null) return 'empty';
    return seat.kind === 'player' ? `player:${seat.playerId}` : `guest:${seat.name}`;
}
