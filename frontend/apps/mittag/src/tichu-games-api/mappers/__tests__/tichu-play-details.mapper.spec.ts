import { describe, expect, it } from 'vitest';

import { tichuPlayDetailsFrom } from '@/tichu-games-api/mappers/tichu-play-details.mapper.ts';

describe('tichuPlayDetailsFrom', () => {
    it('maps the two teams of a Tichu Play to their scores', () => {
        expect(
            tichuPlayDetailsFrom({
                beschiss: false,
                teams: [
                    { baseScore: 50, score: 150 },
                    { baseScore: 40, score: -50 },
                ],
            }),
        ).toEqual({ teamScores: [150, -50] });
    });

    it('ignores the fields the list does not read', () => {
        expect(
            tichuPlayDetailsFrom({
                beschiss: true,
                teams: [{ baseScore: 50, score: 60, bombs: 2 }, { score: 40 }],
            }),
        ).toEqual({ teamScores: [60, 40] });
    });

    it('gives null for details without two team scores', () => {
        expect(tichuPlayDetailsFrom({ teams: [{ score: 60 }] })).toBeNull();
        expect(tichuPlayDetailsFrom(null)).toBeNull();
    });

    it('gives null for a score that is not a whole number', () => {
        expect(tichuPlayDetailsFrom({ teams: [{ score: 'many' }, { score: 40 }] })).toBeNull();
    });
});
