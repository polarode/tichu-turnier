import type { RebelPrincessPlayDetails } from '@/domain/rebel-princess-play.domain.ts';
import { rebelPrincessPlayDetailsDtoSchema } from '@/rebel-princess-api/dtos/rebel-princess-play-details.dto.ts';

/**
 * A listed Play's raw details → the Rebel Princess details its card shows, or null when they cannot be
 * read: the card then falls back to the generic one. Every field must read, as for a Tichu Match.
 */
export function rebelPrincessPlayDetailsFrom(raw: unknown): RebelPrincessPlayDetails | null {
    const parsed = rebelPrincessPlayDetailsDtoSchema.safeParse(raw);
    if (!parsed.success) return null;
    const { status, roundCount, standings, winnerSeats } = parsed.data;
    return { status, roundCount, standings, winnerSeats };
}
