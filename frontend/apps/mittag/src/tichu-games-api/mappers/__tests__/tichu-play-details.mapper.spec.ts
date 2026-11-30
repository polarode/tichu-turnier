import { describe, expect, it } from 'vitest';

import { tichuPlayDetailsFrom } from '@/tichu-games-api/mappers/tichu-play-details.mapper.ts';

const SEATS = [
    { seat: 0, position: 1, call: 'SMALL', bombs: 0 },
    { seat: 1, position: null, call: 'NONE', bombs: 2 },
    { seat: 2, position: 2, call: 'GRAND', bombs: 0 },
    { seat: 3, position: 3, call: 'NONE', bombs: 1 },
];

describe('tichuPlayDetailsFrom', () => {
    it('maps the full details of a Tichu Play: scores, flags and seats', () => {
        expect(
            tichuPlayDetailsFrom({
                beschiss: true,
                doubleWin: true,
                teams: [
                    { baseScore: 60, score: 160 },
                    { baseScore: 40, score: 40 },
                ],
                seats: SEATS,
            }),
        ).toEqual({
            teamScores: [160, 40],
            beschiss: true,
            doubleWin: true,
            seats: [
                { seat: 0, position: 1, call: 'SMALL', bombs: 0 },
                { seat: 1, position: null, call: 'NONE', bombs: 2 },
                { seat: 2, position: 2, call: 'GRAND', bombs: 0 },
                { seat: 3, position: 3, call: 'NONE', bombs: 1 },
            ],
        });
    });

    it('maps the scores of an old-shape Tichu Play, with the flags off and no seats', () => {
        expect(
            tichuPlayDetailsFrom({
                beschiss: false,
                teams: [
                    { baseScore: 50, score: 150 },
                    { baseScore: 40, score: -50 },
                ],
            }),
        ).toEqual({
            teamScores: [150, -50],
            beschiss: false,
            doubleWin: false,
            seats: null,
        });
    });

    it('ignores the fields the list does not read', () => {
        expect(
            tichuPlayDetailsFrom({
                teams: [{ baseScore: 50, score: 60, bombs: 2 }, { score: 40 }],
                rounds: 7,
            }),
        ).toMatchObject({ teamScores: [60, 40] });
    });

    it('keeps the scores and drops the seats when the seats are invalid', () => {
        expect(
            tichuPlayDetailsFrom({
                teams: [{ score: 60 }, { score: 40 }],
                doubleWin: true,
                seats: [{ seat: 0, position: 1, call: 'HUGE', bombs: 0 }],
            }),
        ).toEqual({
            teamScores: [60, 40],
            beschiss: false,
            doubleWin: true,
            seats: null,
        });
    });

    it('reads a flag that is not a boolean as off', () => {
        expect(
            tichuPlayDetailsFrom({ beschiss: 'ja', teams: [{ score: 60 }, { score: 40 }] }),
        ).toMatchObject({ beschiss: false });
    });

    it('gives null for details without two team scores', () => {
        expect(tichuPlayDetailsFrom({ teams: [{ score: 60 }] })).toBeNull();
        expect(tichuPlayDetailsFrom(null)).toBeNull();
    });

    it('gives null for a score that is not a whole number', () => {
        expect(tichuPlayDetailsFrom({ teams: [{ score: 'many' }, { score: 40 }] })).toBeNull();
    });
});
