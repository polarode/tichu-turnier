import { describe, expect, it } from 'vitest';

import type { Matchup, RecordedGame, TeamTable, TeamTableTeam } from '@/domain/game.domain.ts';
import { emptyFormState, type GameFormState } from '@tichu/rules/game-form.model.ts';
import {
    fromRecordedGame,
    toWriteInput,
    victoryPoints,
} from '@/features/scoring/game-form.model.ts';

const table: TeamTable = {
    forfeits: [],
    withdrawnTeamIds: [],
    tournamentId: 't-1',
    roundNumber: 1,
    tableNumber: 1,
    confirmation: { status: 'PLAYING', confirmedTeamIds: [] },
    grandTichuBonus: 200,
    doubleWinBonus: 200,
    teams: [
        {
            teamId: 'team-a',
            teamName: 'Team Alpha',
            players: [
                { playerId: 'a1', name: 'Alice' },
                { playerId: 'a2', name: 'Anna' },
            ],
        },
        {
            teamId: 'team-b',
            teamName: 'Team Beta',
            players: [
                { playerId: 'b1', name: 'Bob' },
                { playerId: 'b2', name: 'Ben' },
            ],
        },
    ],
    trio: false,
    schedule: [1, 2, 3, 4].map((gameNumber) => ({ gameNumber, teamIds: ['team-a', 'team-b'] })),
};

/** A normal table's matchup: both seated teams play every game. */
const matchup: Matchup = [table.teams[0], table.teams[1]];

const gamma: TeamTableTeam = {
    teamId: 'team-c',
    teamName: 'Team Gamma',
    players: [
        { playerId: 'c1', name: 'Cleo' },
        { playerId: 'c2', name: 'Carl' },
    ],
};

describe('victoryPoints', () => {
    const state = (positions: GameFormState['positions']): GameFormState => ({
        positions,
        calls: ['NONE', 'NONE', 'NONE', 'NONE'],
        bombs: [0, 0, 0, 0],
        baseScoreTeam0: 50,
        beschiss: false,
    });

    it('is null while the result is incomplete', () => {
        expect(victoryPoints(state([1, 3, 2, null]), [50, 50])).toBeNull();
    });

    it('gives the team ahead on points 2 and the other 0 on a normal win', () => {
        expect(victoryPoints(state([1, 3, 2, 4]), [60, 40])).toEqual([2, 0]);
    });

    it('gives each team 1 on a tie', () => {
        expect(victoryPoints(state([1, 3, 2, 4]), [50, 50])).toEqual([1, 1]);
    });

    it('gives the double-win team 3 even when a failed call levels the points', () => {
        expect(victoryPoints(state([null, null, 2, 1]), [0, 0])).toEqual([0, 3]);
        expect(victoryPoints(state([1, 2, null, null]), [0, 0])).toEqual([3, 0]);
    });

    it('is null on a double win with a third position also assigned', () => {
        expect(victoryPoints(state([1, 2, 3, null]), [0, 0])).toBeNull();
    });
});

describe('toWriteInput', () => {
    it('groups slots into the two teams and carries raw facts only', () => {
        const state: GameFormState = {
            positions: [1, 3, 2, 4],
            calls: ['SMALL', 'NONE', 'NONE', 'NONE'],
            bombs: [0, 1, 0, 0],
            baseScoreTeam0: 55,
            beschiss: true,
        };
        const input = toWriteInput(state, matchup, 1, null);

        expect(input).toEqual({
            gameNumber: 1,
            beschiss: true,
            version: null,
            teams: [
                {
                    teamId: 'team-a',
                    baseScore: 55,
                    players: [
                        { playerId: 'a1', position: 1, call: 'SMALL', bombs: 0 },
                        { playerId: 'a2', position: 3, call: 'NONE', bombs: 1 },
                    ],
                },
                {
                    teamId: 'team-b',
                    baseScore: 45,
                    players: [
                        { playerId: 'b1', position: 2, call: 'NONE', bombs: 0 },
                        { playerId: 'b2', position: 4, call: 'NONE', bombs: 0 },
                    ],
                },
            ],
        });
    });

    it('forces base 0/0 and keeps losers position null on a double win', () => {
        const state: GameFormState = {
            positions: [1, 2, null, null],
            calls: ['NONE', 'NONE', 'NONE', 'NONE'],
            bombs: [0, 0, 0, 0],
            baseScoreTeam0: 55,
            beschiss: false,
        };
        const input = toWriteInput(state, matchup, 2, 7);

        expect(input.version).toBe(7);
        expect(input.teams[0].baseScore).toBe(0);
        expect(input.teams[1].baseScore).toBe(0);
        expect(input.teams[1].players.map((p) => p.position)).toEqual([null, null]);
    });

    it("builds the payload for the selected game's matchup, e.g. Alpha vs Gamma at a trio table", () => {
        const input = toWriteInput(emptyFormState(), [table.teams[0], gamma], 2, null);

        expect(input.teams.map((team) => team.teamId)).toEqual(['team-a', 'team-c']);
        expect(input.teams[1].players.map((p) => p.playerId)).toEqual(['c1', 'c2']);
    });
});

describe('fromRecordedGame', () => {
    it('rebuilds grid state from a stored game, mapping by player id', () => {
        const game: RecordedGame = {
            gameNumber: 1,
            version: 3,
            beschiss: true,
            teams: [
                {
                    teamId: 'team-a',
                    baseScore: 60,
                    players: [
                        {
                            playerId: 'a1',
                            position: 1,
                            call: 'GRAND',
                            bombs: 2,
                            tichuSuccess: true,
                        },
                        {
                            playerId: 'a2',
                            position: 4,
                            call: 'NONE',
                            bombs: 0,
                            tichuSuccess: false,
                        },
                    ],
                },
                {
                    teamId: 'team-b',
                    baseScore: 40,
                    players: [
                        {
                            playerId: 'b1',
                            position: 2,
                            call: 'NONE',
                            bombs: 0,
                            tichuSuccess: false,
                        },
                        {
                            playerId: 'b2',
                            position: 3,
                            call: 'NONE',
                            bombs: 0,
                            tichuSuccess: false,
                        },
                    ],
                },
            ],
            correction: null,
            outcome: {
                tichuSuccesses: ['a1'],
                doubleWinTeam: null,
                teamPoints: { 'team-a': 260, 'team-b': 40 },
                victoryPoints: { 'team-a': 2, 'team-b': 0 },
            },
        };

        expect(fromRecordedGame(game, matchup)).toEqual({
            positions: [1, 4, 2, 3],
            calls: ['GRAND', 'NONE', 'NONE', 'NONE'],
            bombs: [2, 0, 0, 0],
            baseScoreTeam0: 60,
            beschiss: true,
        });
    });

    it('keys by id, not position — stored team/player order may differ from the table', () => {
        // The stored game lists team-b first and, within each team, the second
        // roster player first. A positional rebuild would scramble the grid and
        // load team-b's base score into slot 0; keying by id must not.
        const game: RecordedGame = {
            gameNumber: 1,
            version: 3,
            beschiss: false,
            teams: [
                {
                    teamId: 'team-b',
                    baseScore: 40,
                    players: [
                        {
                            playerId: 'b2',
                            position: 3,
                            call: 'NONE',
                            bombs: 0,
                            tichuSuccess: false,
                        },
                        {
                            playerId: 'b1',
                            position: 2,
                            call: 'NONE',
                            bombs: 1,
                            tichuSuccess: false,
                        },
                    ],
                },
                {
                    teamId: 'team-a',
                    baseScore: 60,
                    players: [
                        {
                            playerId: 'a2',
                            position: 4,
                            call: 'NONE',
                            bombs: 0,
                            tichuSuccess: false,
                        },
                        {
                            playerId: 'a1',
                            position: 1,
                            call: 'SMALL',
                            bombs: 0,
                            tichuSuccess: true,
                        },
                    ],
                },
            ],
            correction: null,
            outcome: {
                tichuSuccesses: ['a1'],
                doubleWinTeam: null,
                teamPoints: { 'team-a': 160, 'team-b': 40 },
                victoryPoints: { 'team-a': 2, 'team-b': 0 },
            },
        };

        // Slots follow the TABLE order (a1, a2, b1, b2), not the stored order,
        // and baseScoreTeam0 is team-a's 60 (slot-0 team), not team-b's 40.
        expect(fromRecordedGame(game, matchup)).toEqual({
            positions: [1, 4, 2, 3],
            calls: ['SMALL', 'NONE', 'NONE', 'NONE'],
            bombs: [0, 0, 1, 0],
            baseScoreTeam0: 60,
            beschiss: false,
        });
    });
});
