import { describe, expect, it } from 'vitest';

import type { Participant } from '@/domain/play.domain.ts';
import { toTichuGameInput } from '@/features/games/tichu/game-form.model.ts';
import type { GameFormValues } from '@tichu/rules/game-schemas.ts';

const seats: [Participant, Participant, Participant, Participant] = [
    { kind: 'player', playerId: 'player-1', name: 'Anna' },
    { kind: 'guest', name: 'Gerd' },
    { kind: 'player', playerId: 'player-2', name: 'Ben' },
    { kind: 'player', playerId: 'player-3', name: 'Carl' },
];

describe('toTichuGameInput', () => {
    it('groups the four seats into two teams and complements team 2 of a normal game to 100', () => {
        const values: GameFormValues = {
            positions: [1, 3, 2, 4],
            calls: ['GRAND', 'NONE', 'SMALL', 'NONE'],
            bombs: [0, 1, 0, 2],
            baseScoreTeam0: 60,
            beschiss: false,
        };

        expect(toTichuGameInput(values, seats)).toStrictEqual({
            beschiss: false,
            teams: [
                {
                    baseScore: 60,
                    seats: [
                        {
                            participant: seats[0],
                            position: 1,
                            call: 'GRAND',
                            bombs: 0,
                        },
                        {
                            participant: seats[1],
                            position: 3,
                            call: 'NONE',
                            bombs: 1,
                        },
                    ],
                },
                {
                    baseScore: 40,
                    seats: [
                        {
                            participant: seats[2],
                            position: 2,
                            call: 'SMALL',
                            bombs: 0,
                        },
                        {
                            participant: seats[3],
                            position: 4,
                            call: 'NONE',
                            bombs: 2,
                        },
                    ],
                },
            ],
        });
    });

    it('sends base scores 0 and 0 and no position for the losers of a double win', () => {
        const values: GameFormValues = {
            positions: [1, 2, null, null],
            calls: ['NONE', 'NONE', 'NONE', 'NONE'],
            bombs: [0, 0, 0, 0],
            baseScoreTeam0: 60,
            beschiss: true,
        };

        expect(toTichuGameInput(values, seats)).toStrictEqual({
            beschiss: true,
            teams: [
                {
                    baseScore: 0,
                    seats: [
                        {
                            participant: seats[0],
                            position: 1,
                            call: 'NONE',
                            bombs: 0,
                        },
                        {
                            participant: seats[1],
                            position: 2,
                            call: 'NONE',
                            bombs: 0,
                        },
                    ],
                },
                {
                    baseScore: 0,
                    seats: [
                        {
                            participant: seats[2],
                            position: null,
                            call: 'NONE',
                            bombs: 0,
                        },
                        {
                            participant: seats[3],
                            position: null,
                            call: 'NONE',
                            bombs: 0,
                        },
                    ],
                },
            ],
        });
    });
});
