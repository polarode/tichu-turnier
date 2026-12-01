import { describe, expect, it } from 'vitest';

import { carriedPrincesses } from '@/features/games/rebel-princess/round-carry-over.ts';
import type { RebelPrincessRound } from '@/domain/rebel-princess-play.domain.ts';

const round = (number: number, princesses: (string | null)[]): RebelPrincessRound => ({
    number,
    card: 'MASQUERADE_BALL',
    recordedAt: new Date('2026-12-01T18:00:00Z'),
    seats: princesses.map((princess, seat) => ({
        seat,
        proposals: 5,
        princess: princess as RebelPrincessRound['seats'][number]['princess'],
    })),
});

describe('carriedPrincesses', () => {
    it('carries each seat its princess from its most recent Round that had one', () => {
        const rounds = [
            round(1, ['CINDERELLA', null, 'SNOW_WHITE']),
            round(2, [null, 'ALICE', 'SNOW_WHITE']),
            round(3, [null, null, 'ALICE']),
        ];

        expect(carriedPrincesses(rounds, 3)).toEqual(['CINDERELLA', 'ALICE', 'ALICE']);
    });

    it('answers no princess for every seat when no Round was played', () => {
        expect(carriedPrincesses([], 4)).toEqual([null, null, null, null]);
    });

    it('answers null for a seat whose player never had a princess', () => {
        expect(carriedPrincesses([round(1, ['CINDERELLA', null, null])], 3)).toEqual([
            'CINDERELLA',
            null,
            null,
        ]);
    });
});
