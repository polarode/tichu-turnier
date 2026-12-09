import { describe, expect, it } from 'vitest';

import type { RebelPrincessRound } from '@/domain/rebel-princess-play.domain.ts';
import type { Participant, PlaySeat } from '@/domain/play.domain.ts';
import {
    carriedPrincessOf,
    carriedPrincesses,
} from '@/features/games/rebel-princess/round-carry-over.ts';

const anna: Participant = { kind: 'player', playerId: 'p-1', name: 'Anna Berg' };
const bernd: Participant = { kind: 'player', playerId: 'p-2', name: 'Bernd Koch' };
const tom: Participant = { kind: 'guest', name: 'Tom' };

/** The Play's participants in seat order. */
const participants: PlaySeat[] = [
    { seat: 0, participant: anna },
    { seat: 1, participant: tom },
    { seat: 2, participant: bernd },
];

const round = (number: number, princesses: (string | null)[]): RebelPrincessRound => ({
    number,
    card: 'MASQUERADE_BALL',
    beschiss: false,
    recordedAt: new Date('2026-12-01T18:00:00Z'),
    seats: princesses.map((princess, seat) => ({
        seat,
        proposals: 5,
        princess: princess as RebelPrincessRound['seats'][number]['princess'],
    })),
});

/** A Play as the carry-over reads it: its Rounds and its participants. */
const playOf = (rounds: RebelPrincessRound[]) => ({ rounds, participants });

describe('carriedPrincesses', () => {
    it('carries each participant its princess from its most recent Round that had one', () => {
        const play = playOf([
            round(1, ['CINDERELLA', null, 'SNOW_WHITE']),
            round(2, [null, 'ALICE', 'SNOW_WHITE']),
            round(3, [null, null, 'ALICE']),
        ]);

        expect(carriedPrincesses(play, [anna, tom, bernd])).toEqual([
            'CINDERELLA',
            'ALICE',
            'ALICE',
        ]);
    });

    it('follows the participant, not the seat, when the line-up changed', () => {
        const play = playOf([round(1, ['CINDERELLA', null, 'SNOW_WHITE'])]);

        // Bernd took Anna's seat in the next Round's line-up.
        expect(carriedPrincesses(play, [bernd, tom, anna])).toEqual([
            'SNOW_WHITE',
            null,
            'CINDERELLA',
        ]);
    });

    it('matches Guests by normalized name', () => {
        const play = playOf([round(1, ['CINDERELLA', 'ALICE', null])]);
        const otherTom: Participant = { kind: 'guest', name: '  tom ' };

        expect(carriedPrincesses(play, [anna, otherTom, bernd])).toEqual([
            'CINDERELLA',
            'ALICE',
            null,
        ]);
    });

    it('answers no princess for every seat when no Round was played', () => {
        expect(carriedPrincesses(playOf([]), [anna, tom, bernd, null])).toEqual([
            null,
            null,
            null,
            null,
        ]);
    });

    it('answers null for a participant whose Rounds never had a princess', () => {
        expect(
            carriedPrincesses(playOf([round(1, ['CINDERELLA', null, null])]), [anna, tom]),
        ).toEqual(['CINDERELLA', null]);
    });
});

describe('carriedPrincessOf', () => {
    it('answers the Princess one participant carries', () => {
        const play = playOf([round(1, ['CINDERELLA', null, 'SNOW_WHITE'])]);

        expect(carriedPrincessOf(play, bernd)).toBe('SNOW_WHITE');
    });

    it('answers null for an empty seat and for a participant without a Princess', () => {
        const play = playOf([round(1, ['CINDERELLA', null, null])]);

        expect(carriedPrincessOf(play, null)).toBeNull();
        expect(carriedPrincessOf(play, tom)).toBeNull();
    });
});
