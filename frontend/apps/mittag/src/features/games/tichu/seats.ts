import type { Participant } from '@/domain/play.domain.ts';

/** The team index (0 = Team 1, 1 = Team 2) of a seat: seats 0–1 are Team 1, seats 2–3 are Team 2. */
export function teamOfSeat(seat: number): 0 | 1 {
    return seat < 2 ? 0 : 1;
}

/** Whether a seat is in the Match's line-up, seats 0–3 (the first Game's seats); seats from 4 on are substitutes. */
export function isLineUpSeat(seat: number): boolean {
    return seat >= 0 && seat <= 3;
}

/** Four seats: 0–1 are Team 1, 2–3 are Team 2. Held by the screen that shows the line-up. */
export type Seats = [
    Participant | null,
    Participant | null,
    Participant | null,
    Participant | null,
];
