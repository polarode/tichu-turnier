import type { Participant } from '@/domain/play.domain.ts';

/** Four seats: 0–1 are Team 1, 2–3 are Team 2. Held by the screen that shows the line-up. */
export type Seats = [
    Participant | null,
    Participant | null,
    Participant | null,
    Participant | null,
];
