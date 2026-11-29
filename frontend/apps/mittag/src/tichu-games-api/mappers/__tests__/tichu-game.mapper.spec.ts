import { describe, expect, it } from 'vitest';

import type { TichuGameInput } from '@/domain/tichu-game.domain.ts';
import {
    tichuGameFromDto,
    tichuGameInputToDto,
} from '@/tichu-games-api/mappers/tichu-game.mapper.ts';
import { tichuGameDtoSchema } from '@/tichu-games-api/dtos/tichu-game.dto.ts';

describe('tichuGameInputToDto', () => {
    it('sends a Player seat with its playerId only and a Guest seat with its guestName only', () => {
        const input: TichuGameInput = {
            beschiss: true,
            teams: [
                {
                    baseScore: 60,
                    seats: [
                        {
                            participant: { kind: 'player', playerId: 'player-1', name: 'Anna' },
                            position: 1,
                            call: 'SMALL',
                            bombs: 2,
                        },
                        {
                            participant: { kind: 'guest', name: 'Gerd' },
                            position: null,
                            call: 'NONE',
                            bombs: 0,
                        },
                    ],
                },
                {
                    baseScore: 40,
                    seats: [
                        {
                            participant: { kind: 'player', playerId: 'player-2', name: 'Ben' },
                            position: 2,
                            call: 'GRAND',
                            bombs: 0,
                        },
                        {
                            participant: { kind: 'player', playerId: 'player-3', name: 'Carl' },
                            position: 3,
                            call: 'NONE',
                            bombs: 1,
                        },
                    ],
                },
            ],
        };

        expect(tichuGameInputToDto(input)).toStrictEqual({
            beschiss: true,
            teams: [
                {
                    baseScore: 60,
                    seats: [
                        { playerId: 'player-1', position: 1, call: 'SMALL', bombs: 2 },
                        { guestName: 'Gerd', position: null, call: 'NONE', bombs: 0 },
                    ],
                },
                {
                    baseScore: 40,
                    seats: [
                        { playerId: 'player-2', position: 2, call: 'GRAND', bombs: 0 },
                        { playerId: 'player-3', position: 3, call: 'NONE', bombs: 1 },
                    ],
                },
            ],
        });
    });
});

describe('tichuGameFromDto', () => {
    it('maps a stored Game to the domain model, a Player seat by id and name, a Guest seat by name', () => {
        const dto = tichuGameDtoSchema.parse({
            playId: 'play-7',
            startedAt: '2026-11-29T19:30:00Z',
            beschiss: false,
            teams: [
                {
                    baseScore: 60,
                    score: 150,
                    seats: [
                        {
                            playerId: 'player-1',
                            name: 'Anna',
                            guestName: null,
                            position: 1,
                            call: 'GRAND',
                            bombs: 0,
                        },
                        {
                            playerId: null,
                            name: null,
                            guestName: 'Gerd',
                            position: null,
                            call: 'NONE',
                            bombs: 3,
                        },
                    ],
                },
                {
                    baseScore: 40,
                    score: -50,
                    seats: [
                        {
                            playerId: 'player-2',
                            name: 'Ben',
                            guestName: null,
                            position: 2,
                            call: 'NONE',
                            bombs: 0,
                        },
                        {
                            playerId: 'player-3',
                            name: 'Carl',
                            guestName: null,
                            position: 3,
                            call: 'SMALL',
                            bombs: 0,
                        },
                    ],
                },
            ],
        });

        expect(tichuGameFromDto(dto)).toEqual({
            playId: 'play-7',
            startedAt: new Date('2026-11-29T19:30:00Z'),
            beschiss: false,
            teams: [
                {
                    baseScore: 60,
                    score: 150,
                    seats: [
                        {
                            participant: { kind: 'player', playerId: 'player-1', name: 'Anna' },
                            position: 1,
                            call: 'GRAND',
                            bombs: 0,
                        },
                        {
                            participant: { kind: 'guest', name: 'Gerd' },
                            position: null,
                            call: 'NONE',
                            bombs: 3,
                        },
                    ],
                },
                {
                    baseScore: 40,
                    score: -50,
                    seats: [
                        {
                            participant: { kind: 'player', playerId: 'player-2', name: 'Ben' },
                            position: 2,
                            call: 'NONE',
                            bombs: 0,
                        },
                        {
                            participant: { kind: 'player', playerId: 'player-3', name: 'Carl' },
                            position: 3,
                            call: 'SMALL',
                            bombs: 0,
                        },
                    ],
                },
            ],
        });
    });
});
