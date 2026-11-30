import type { TichuPlayDetails } from '@/domain/tichu-game.domain.ts';
import {
    tichuPlayDetailsDtoSchema,
    tichuPlaySeatsDtoSchema,
} from '@/tichu-games-api/dtos/tichu-play-details.dto.ts';

/**
 * A recent Play's raw details → the Tichu details the card shows, or null when the team scores
 * cannot be read. A flag that is not `true` reads as off; seats that are absent or invalid read as
 * null. Fields the card does not use are ignored.
 */
export function tichuPlayDetailsFrom(raw: unknown): TichuPlayDetails | null {
    const parsed = tichuPlayDetailsDtoSchema.safeParse(raw);
    if (!parsed.success) return null;
    const seats = tichuPlaySeatsDtoSchema.safeParse(parsed.data.seats);
    const [first, second] = parsed.data.teams;
    return {
        teamScores: [first.score, second.score],
        beschiss: parsed.data.beschiss === true,
        doubleWin: parsed.data.doubleWin === true,
        seats: seats.success ? seats.data : null,
    };
}
