import { describe, expect, it } from 'vitest';

import { tichuPlayDetailsFrom } from '@/tichu-games-api/mappers/tichu-play-details.mapper.ts';

const SEATS = [
    { seat: 0, position: 1, call: 'SMALL', bombs: 0 },
    { seat: 1, position: null, call: 'NONE', bombs: 2 },
    { seat: 2, position: 2, call: 'GRAND', bombs: 0 },
    { seat: 3, position: 3, call: 'NONE', bombs: 1 },
];

describe('tichuPlayDetailsFrom: a Standalone Game', () => {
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
            kind: 'standalone',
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

    it('reads the Standalone kind the backend sends and maps the same fields', () => {
        expect(
            tichuPlayDetailsFrom({
                kind: 'STANDALONE',
                beschiss: false,
                doubleWin: false,
                teams: [
                    { baseScore: 50, score: 150 },
                    { baseScore: 40, score: -50 },
                ],
                seats: SEATS,
            }),
        ).toMatchObject({ kind: 'standalone', teamScores: [150, -50], seats: expect.any(Array) });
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
            kind: 'standalone',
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
        ).toMatchObject({ kind: 'standalone', teamScores: [60, 40] });
    });

    it('keeps the scores and drops the seats when the seats are invalid', () => {
        expect(
            tichuPlayDetailsFrom({
                teams: [{ score: 60 }, { score: 40 }],
                doubleWin: true,
                seats: [{ seat: 0, position: 1, call: 'HUGE', bombs: 0 }],
            }),
        ).toEqual({
            kind: 'standalone',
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

describe('tichuPlayDetailsFrom: a Match', () => {
    it('maps a running Match: its target, status, totals and Game count, with no winner', () => {
        expect(
            tichuPlayDetailsFrom({
                kind: 'MATCH',
                target: 500,
                status: 'RUNNING',
                winningSide: null,
                totals: [620, 480],
                gameCount: 2,
            }),
        ).toEqual({
            kind: 'match',
            target: 500,
            status: 'RUNNING',
            winningSide: null,
            totals: [620, 480],
            gameCount: 2,
        });
    });

    it('maps a won Match with its winning Side', () => {
        expect(
            tichuPlayDetailsFrom({
                kind: 'MATCH',
                target: 1000,
                status: 'WON',
                winningSide: 1,
                totals: [640, 1010],
                gameCount: 7,
            }),
        ).toEqual({
            kind: 'match',
            target: 1000,
            status: 'WON',
            winningSide: 1,
            totals: [640, 1010],
            gameCount: 7,
        });
    });

    it('maps a drawn or abandoned Match, which has no winning Side', () => {
        expect(
            tichuPlayDetailsFrom({
                kind: 'MATCH',
                target: 500,
                status: 'ABANDONED',
                winningSide: null,
                totals: [0, 0],
                gameCount: 0,
            }),
        ).toMatchObject({ kind: 'match', status: 'ABANDONED', winningSide: null, gameCount: 0 });
    });

    it('gives null for a Match whose status is not one the frontend knows', () => {
        expect(
            tichuPlayDetailsFrom({
                kind: 'MATCH',
                target: 500,
                status: 'PAUSED',
                winningSide: null,
                totals: [0, 0],
                gameCount: 0,
            }),
        ).toBeNull();
    });

    it('gives null for a Match whose totals are missing', () => {
        expect(
            tichuPlayDetailsFrom({
                kind: 'MATCH',
                target: 500,
                status: 'RUNNING',
                winningSide: null,
                gameCount: 0,
            }),
        ).toBeNull();
    });

    it('gives null for a kind the frontend does not know', () => {
        expect(
            tichuPlayDetailsFrom({ kind: 'TOURNAMENT', teams: [{ score: 60 }, { score: 40 }] }),
        ).toBeNull();
    });
});
