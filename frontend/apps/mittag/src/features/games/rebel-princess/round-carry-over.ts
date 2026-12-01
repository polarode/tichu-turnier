import type { RebelPrincessRound } from '@/domain/rebel-princess-play.domain.ts';
import type { Princess } from '@/vocabulary/princess.enum.ts';

/**
 * The Princess each seat starts a new Round with: the one from the seat's most recent Round that had
 * a Princess. A later Round without one does not clear it. Rounds come oldest first; a seat with no
 * Princess in any Round gets null. The line-up does not change within a Play, so seat numbers carry
 * the player across Rounds.
 */
export function carriedPrincesses(
    rounds: readonly RebelPrincessRound[],
    seatCount: number,
): (Princess | null)[] {
    return Array.from({ length: seatCount }, (_, seat) => {
        for (let index = rounds.length - 1; index >= 0; index -= 1) {
            const princess = rounds[index]?.seats.find((entry) => entry.seat === seat)?.princess;
            if (princess) return princess;
        }
        return null;
    });
}
