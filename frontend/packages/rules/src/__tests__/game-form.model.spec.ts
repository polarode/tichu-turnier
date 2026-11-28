import { describe, expect, it } from 'vitest';

import {
    complementBaseScore,
    doubleWinTeam,
    emptyFormState,
    gameWinner,
    isCompleteResult,
    nextFinishPosition,
    teamPoints,
    withSlot,
    type GameFormState,
} from '../game-form.model.ts';
import { STANDARD_BONUSES, type ScoringBonuses } from '../scoring-bonuses.ts';

describe('nextFinishPosition', () => {
    it('assigns the lowest unused position 1..4', () => {
        expect(nextFinishPosition([null, null, null, null])).toBe(1);
        expect(nextFinishPosition([1, null, 2, null])).toBe(3);
        expect(nextFinishPosition([2, null, null, null])).toBe(1);
    });

    it('returns null when all four are taken', () => {
        expect(nextFinishPosition([1, 2, 3, 4])).toBeNull();
    });
});

describe('doubleWinTeam', () => {
    it('detects a double win when positions 1 and 2 belong to the same team', () => {
        // slots 0,1 = team 0; a team-0 double win.
        expect(doubleWinTeam([1, 2, null, null])).toBe(0);
        expect(doubleWinTeam([2, 1, null, null])).toBe(0);
        // team-1 double win (slots 2,3).
        expect(doubleWinTeam([null, null, 1, 2])).toBe(1);
    });

    it('is null for a normal game where 1 and 2 are split across teams', () => {
        expect(doubleWinTeam([1, 3, 2, 4])).toBeNull();
    });

    it('is null until both leading positions are assigned', () => {
        expect(doubleWinTeam([1, null, null, null])).toBeNull();
    });
});

describe('complementBaseScore', () => {
    it('derives team 1 as the 100-complement in a normal game', () => {
        expect(complementBaseScore(55, false)).toBe(45);
        expect(complementBaseScore(-25, false)).toBe(125);
    });

    it('is 0 on a double win (base forced 0/0)', () => {
        expect(complementBaseScore(55, true)).toBe(0);
    });
});

describe('teamPoints totals', () => {
    const totals = (state: GameFormState, bonuses: ScoringBonuses) =>
        teamPoints(state, bonuses).map((team) => team.total);

    it('adds a successful small-Tichu bonus to the caller team', () => {
        const state: GameFormState = {
            positions: [1, 3, 2, 4],
            calls: ['SMALL', 'NONE', 'NONE', 'NONE'],
            bombs: [0, 0, 0, 0],
            baseScoreTeam0: 55,
            beschiss: false,
        };
        expect(totals(state, STANDARD_BONUSES)).toEqual([155, 45]);
    });

    it('subtracts a failed grand-Tichu bonus', () => {
        const state: GameFormState = {
            positions: [3, 4, 1, 2],
            calls: ['GRAND', 'NONE', 'NONE', 'NONE'],
            bombs: [0, 0, 0, 0],
            baseScoreTeam0: 50,
            beschiss: false,
        };
        // team 1 took 1+2 -> double win, so both base scores are forced to 0.
        // team 0 called grand and did not finish first: 0 - 200 = -200.
        // team 1: base 0 + 200 double-win bonus = 200.
        expect(totals(state, STANDARD_BONUSES)).toEqual([-200, 200]);
    });

    it('counts a grand Tichu with the tournament bonus, here 100', () => {
        const state: GameFormState = {
            positions: [1, 3, 2, 4],
            calls: ['GRAND', 'NONE', 'GRAND', 'NONE'],
            bombs: [0, 0, 0, 0],
            baseScoreTeam0: 50,
            beschiss: false,
        };
        // team 0's grand succeeded: 50 + 100; team 1's failed: 50 - 100.
        expect(totals(state, { ...STANDARD_BONUSES, grandTichuBonus: 100 })).toEqual([150, -50]);
    });

    it('awards the +200 double-win bonus and forces base 0/0', () => {
        const state: GameFormState = {
            positions: [1, 2, null, null],
            calls: ['NONE', 'NONE', 'NONE', 'NONE'],
            bombs: [0, 0, 0, 0],
            baseScoreTeam0: 55, // ignored on a double win
            beschiss: false,
        };
        expect(totals(state, STANDARD_BONUSES)).toEqual([200, 0]);
    });

    it('counts a double win with the tournament bonus, here 100', () => {
        const state: GameFormState = {
            positions: [null, null, 2, 1],
            calls: ['NONE', 'NONE', 'NONE', 'SMALL'],
            bombs: [0, 0, 0, 0],
            baseScoreTeam0: 50,
            beschiss: false,
        };
        // team 1 took 1+2: 0 base + 100 small Tichu + 100 double win.
        expect(totals(state, { ...STANDARD_BONUSES, doubleWinBonus: 100 })).toEqual([0, 200]);
    });
});

describe('teamPoints', () => {
    it('has no bonus sources for either team when nobody called', () => {
        const state: GameFormState = {
            positions: [1, 3, 2, 4],
            calls: ['NONE', 'NONE', 'NONE', 'NONE'],
            bombs: [0, 0, 0, 0],
            baseScoreTeam0: 55,
            beschiss: false,
        };
        expect(teamPoints(state, STANDARD_BONUSES)).toEqual([
            { base: 55, bonuses: [], bonus: 0, total: 55 },
            { base: 45, bonuses: [], bonus: 0, total: 45 },
        ]);
    });

    it('lists a failed and a successful small Tichu per team, in slot order', () => {
        const state: GameFormState = {
            positions: [2, 3, 1, 4],
            calls: ['NONE', 'SMALL', 'SMALL', 'NONE'],
            bombs: [0, 0, 0, 0],
            baseScoreTeam0: 55,
            beschiss: false,
        };
        // slot 1 (team 0) failed: 55 - 100 = -45. slot 2 (team 1) finished 1st: 45 + 100 = 145.
        expect(teamPoints(state, STANDARD_BONUSES)).toEqual([
            {
                base: 55,
                bonuses: [{ kind: 'SMALL_TICHU', slot: 1, success: false, points: -100 }],
                bonus: -100,
                total: -45,
            },
            {
                base: 45,
                bonuses: [{ kind: 'SMALL_TICHU', slot: 2, success: true, points: 100 }],
                bonus: 100,
                total: 145,
            },
        ]);
    });

    it('leaves Tichu calls out until someone has finished first', () => {
        const state: GameFormState = {
            positions: [null, 2, null, null],
            calls: ['SMALL', 'NONE', 'GRAND', 'NONE'],
            bombs: [0, 0, 0, 0],
            baseScoreTeam0: 50,
            beschiss: false,
        };
        expect(teamPoints(state, STANDARD_BONUSES)).toEqual([
            { base: 50, bonuses: [], bonus: 0, total: 50 },
            { base: 50, bonuses: [], bonus: 0, total: 50 },
        ]);
    });

    it('nets a failed grand Tichu against the double-win bonus to 0 for the double-win team', () => {
        const state: GameFormState = {
            positions: [null, null, 1, 2],
            calls: ['NONE', 'NONE', 'NONE', 'GRAND'],
            bombs: [0, 0, 0, 0],
            baseScoreTeam0: 50,
            beschiss: false,
        };
        // team 1 double win: base forced 0. slot 3 called grand but finished 2nd: -200,
        // then the +200 double-win bonus. Total 0.
        expect(teamPoints(state, STANDARD_BONUSES)[1]).toEqual({
            base: 0,
            bonuses: [
                { kind: 'GRAND_TICHU', slot: 3, success: false, points: -200 },
                { kind: 'DOUBLE_WIN', points: 200 },
            ],
            bonus: 0,
            total: 0,
        });
    });
});

describe('gameWinner', () => {
    const state = (positions: GameFormState['positions']): GameFormState => ({
        positions,
        calls: ['NONE', 'NONE', 'NONE', 'NONE'],
        bombs: [0, 0, 0, 0],
        baseScoreTeam0: 50,
        beschiss: false,
    });

    it('is the team ahead on points', () => {
        expect(gameWinner(state([2, 4, 1, 3]), [40, 60])).toBe(1);
    });

    it('is nobody on a tie', () => {
        expect(gameWinner(state([1, 3, 2, 4]), [50, 50])).toBeNull();
    });

    it('is the double-win team even when a failed call levels the points', () => {
        expect(gameWinner(state([null, null, 2, 1]), [0, 0])).toBe(1);
    });
});

describe('isCompleteResult', () => {
    it('accepts all four positions as a permutation of 1..4', () => {
        expect(isCompleteResult([2, 4, 1, 3])).toBe(true);
    });

    it('accepts a double win with exactly positions 1 and 2 assigned to one team', () => {
        expect(isCompleteResult([null, null, 2, 1])).toBe(true);
    });

    it('rejects an incomplete normal game', () => {
        expect(isCompleteResult([1, 3, 2, null])).toBe(false);
    });

    it('rejects a double win with a third position also assigned', () => {
        expect(isCompleteResult([1, 2, 3, null])).toBe(false);
        expect(isCompleteResult([1, 2, null, 3])).toBe(false);
    });
});

describe('withSlot', () => {
    it('replaces one slot and preserves the others', () => {
        expect(withSlot([null, null, null, null], 2, 1)).toEqual([null, null, 1, null]);
    });
});

describe('emptyFormState', () => {
    it('starts with no positions, no calls, no bombs and a 50/50 base', () => {
        expect(emptyFormState()).toEqual({
            positions: [null, null, null, null],
            calls: ['NONE', 'NONE', 'NONE', 'NONE'],
            bombs: [0, 0, 0, 0],
            baseScoreTeam0: 50,
            beschiss: false,
        });
    });
});
