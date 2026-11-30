import type { TichuPlayDetails } from '@/domain/tichu-game.domain.ts';
import { tichuPlayDetailsDtoSchema } from '@/tichu-games-api/dtos/tichu-play-details.dto.ts';

/**
 * A recent Play's raw details → the Tichu details the list shows, or null when they do not carry
 * two team scores. Only the scores are read; other fields are ignored.
 */
export function tichuPlayDetailsFrom(raw: unknown): TichuPlayDetails | null {
    const parsed = tichuPlayDetailsDtoSchema.safeParse(raw);
    if (!parsed.success) return null;
    const [first, second] = parsed.data.teams;
    return { teamScores: [first.score, second.score] };
}
