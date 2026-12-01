import { describe, expect, it } from 'vitest';

import type { Participant } from '@/domain/play.domain.ts';
import type { TichuGameSeat, TichuGameTeam } from '@/domain/tichu-game.domain.ts';
import type { TichuMatch, TichuMatchGame } from '@/domain/tichu-match.domain.ts';
import { MatchStatus } from '@/vocabulary/match-status.enum.ts';
import {
    currentLineUp,
    leadingSide,
    nextGameSeats,
    targetProgress,
} from '@/features/games/tichu/match-progress.ts';

const anna: Participant = { kind: 'player', playerId: 'p-1', name: 'Anna Berg' };
const bernd: Participant = { kind: 'player', playerId: 'p-2', name: 'Bernd Koch' };
const carla: Participant = { kind: 'player', playerId: 'p-3', name: 'Carla Ruiz' };
const tom: Participant = { kind: 'guest', name: 'Tom' };
const gerd: Participant = { kind: 'guest', name: 'Gerd' };

const RECORDED_AT = new Date('2026-11-30T19:00:00Z');

function gameSeat(participant: Participant): TichuGameSeat {
    return { participant, position: null, call: 'NONE', bombs: 0 };
}

function gameTeam(first: Participant, second: Participant): TichuGameTeam {
    return { baseScore: 0, score: 0, seats: [gameSeat(first), gameSeat(second)] };
}

/** A recorded Game of the Match with the four participants in seat order. */
function recordedGame(
    number: number,
    [a, b, c, d]: [Participant, Participant, Participant, Participant],
): TichuMatchGame {
    return {
        number,
        recordedAt: RECORDED_AT,
        beschiss: false,
        doubleWin: false,
        teams: [gameTeam(a, b), gameTeam(c, d)],
    };
}

function match(overrides: Partial<TichuMatch> = {}): TichuMatch {
    return {
        playId: 'match-1',
        target: 1000,
        status: MatchStatus.RUNNING,
        winningSide: null,
        totals: [0, 0],
        tie: false,
        startedAt: RECORDED_AT,
        lastActivityAt: RECORDED_AT,
        finishedAt: null,
        lineUp: [
            { seat: 0, participant: anna },
            { seat: 1, participant: bernd },
            { seat: 2, participant: carla },
            { seat: 3, participant: tom },
        ],
        games: [],
        ...overrides,
    };
}

describe('targetProgress', () => {
    it('shows half of a target reached halfway', () => {
        expect(targetProgress(500, 1000)).toBe(50);
    });

    it('rounds to the nearest whole percent', () => {
        expect(targetProgress(333, 1000)).toBe(33);
        expect(targetProgress(336, 1000)).toBe(34);
    });

    it('shows 0 for a negative total', () => {
        expect(targetProgress(-120, 1000)).toBe(0);
    });

    it('caps at 100 once the total is past the target', () => {
        expect(targetProgress(1240, 1000)).toBe(100);
    });

    it('shows 100 for a total exactly at the target', () => {
        expect(targetProgress(1000, 1000)).toBe(100);
    });
});

describe('leadingSide', () => {
    it('names side 0 when it has the higher total', () => {
        expect(leadingSide([420, 310])).toBe(0);
    });

    it('names side 1 when it has the higher total', () => {
        expect(leadingSide([310, 420])).toBe(1);
    });

    it('names no side while the totals are equal', () => {
        expect(leadingSide([500, 500])).toBeNull();
    });
});

describe('nextGameSeats', () => {
    it('seats the match line-up before any Game is recorded', () => {
        expect(nextGameSeats(match())).toEqual([
            { kind: 'player', playerId: 'p-1' },
            { kind: 'player', playerId: 'p-2' },
            { kind: 'player', playerId: 'p-3' },
            { kind: 'guest', name: 'Tom' },
        ]);
    });

    it('seats the line-up of the latest recorded Game, not the start line-up', () => {
        const matchWithGames = match({
            games: [
                recordedGame(1, [anna, bernd, carla, tom]),
                recordedGame(2, [gerd, anna, tom, bernd]),
            ],
        });

        expect(nextGameSeats(matchWithGames)).toEqual([
            { kind: 'guest', name: 'Gerd' },
            { kind: 'player', playerId: 'p-1' },
            { kind: 'guest', name: 'Tom' },
            { kind: 'player', playerId: 'p-2' },
        ]);
    });
});

describe('currentLineUp', () => {
    it('labels each seat with the participant who sits there now', () => {
        const matchWithGames = match({
            games: [recordedGame(1, [anna, bernd, carla, gerd])],
        });

        expect(currentLineUp(matchWithGames)).toEqual([anna, bernd, carla, gerd]);
    });
});
