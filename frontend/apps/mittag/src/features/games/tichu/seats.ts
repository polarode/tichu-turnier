import type { Participant } from '@/domain/play.domain.ts';

/** The team index (0 = Team 1, 1 = Team 2) of a seat: seats 0–1 are Team 1, seats 2–3 are Team 2. */
export function teamOfSeat(seat: number): 0 | 1 {
    return seat < 2 ? 0 : 1;
}

/** Four seats: 0–1 are Team 1, 2–3 are Team 2. Held by the screen that shows the line-up. */
export type Seats = [
    Participant | null,
    Participant | null,
    Participant | null,
    Participant | null,
];
