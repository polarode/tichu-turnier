import type { TichuPlayDetails } from '@/domain/tichu-game.domain.ts';
import {
    tichuMatchPlayDetailsDtoSchema,
    tichuPlayDetailsDtoSchema,
    tichuPlaySeatsDtoSchema,
} from '@/tichu-games-api/dtos/tichu-play-details.dto.ts';

/**
 * A recent Play's raw details → the Tichu details its card shows, or null when they cannot be read.
 * A Match carries `kind` `MATCH` and is read in full; a Standalone Game carries `kind` `STANDALONE`
 * or none (older Plays) and is read as before. Any other kind is unknown and reads as null.
 */
export function tichuPlayDetailsFrom(raw: unknown): TichuPlayDetails | null {
    const kind = kindOf(raw);
    if (kind === 'MATCH') return matchDetailsFrom(raw);
    if (kind === undefined || kind === 'STANDALONE') return standaloneDetailsFrom(raw);
    return null;
}

function kindOf(raw: unknown): unknown {
    return typeof raw === 'object' && raw !== null && 'kind' in raw ? raw.kind : undefined;
}

/** A Match's details: all of them must read, otherwise null. */
function matchDetailsFrom(raw: unknown): TichuPlayDetails | null {
    const parsed = tichuMatchPlayDetailsDtoSchema.safeParse(raw);
    if (!parsed.success) return null;
    const { target, status, winningSide, totals, gameCount } = parsed.data;
    return { kind: 'match', target, status, winningSide, totals, gameCount };
}

/**
 * A Standalone Game's details: the team scores are required. A flag that is not `true` reads as off;
 * seats that are absent or invalid read as null. Fields the card does not use are ignored.
 */
function standaloneDetailsFrom(raw: unknown): TichuPlayDetails | null {
    const parsed = tichuPlayDetailsDtoSchema.safeParse(raw);
    if (!parsed.success) return null;
    const seats = tichuPlaySeatsDtoSchema.safeParse(parsed.data.seats);
    const [first, second] = parsed.data.teams;
    return {
        kind: 'standalone',
        teamScores: [first.score, second.score],
        beschiss: parsed.data.beschiss === true,
        doubleWin: parsed.data.doubleWin === true,
        seats: seats.success ? seats.data : null,
    };
}
