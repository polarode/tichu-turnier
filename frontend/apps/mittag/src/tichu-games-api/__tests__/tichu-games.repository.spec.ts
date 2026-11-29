import MockAdapter from 'axios-mock-adapter';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import type { TichuGameInput } from '@/domain/tichu-game.domain.ts';
import { TichuGamesRepository } from '@/tichu-games-api/tichu-games.repository.ts';
import { apiClient } from '@/shared/api/api-client.ts';

const input: TichuGameInput = {
    beschiss: false,
    teams: [
        {
            baseScore: 60,
            seats: [
                {
                    participant: { kind: 'player', playerId: 'player-1', name: 'Anna' },
                    position: 1,
                    call: 'GRAND',
                    bombs: 0,
                },
                {
                    participant: { kind: 'guest', name: 'Gerd' },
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
                    participant: { kind: 'player', playerId: 'player-2', name: 'Ben' },
                    position: 2,
                    call: 'NONE',
                    bombs: 0,
                },
                {
                    participant: { kind: 'player', playerId: 'player-3', name: 'Carl' },
                    position: 4,
                    call: 'SMALL',
                    bombs: 0,
                },
            ],
        },
    ],
};

describe('TichuGamesRepository', () => {
    let mock: MockAdapter;

    beforeEach(() => {
        mock = new MockAdapter(apiClient);
    });

    afterEach(() => {
        mock.restore();
    });

    it('posts the Game of a Circle as wire seats and maps the stored Game', async () => {
        mock.onPost('/api/circles/mittag-runde/tichu/games').reply(201, {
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
                            position: 3,
                            call: 'NONE',
                            bombs: 1,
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
                            position: 4,
                            call: 'SMALL',
                            bombs: 0,
                        },
                    ],
                },
            ],
        });

        await expect(TichuGamesRepository.record('mittag-runde', input)).resolves.toEqual({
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
                            position: 3,
                            call: 'NONE',
                            bombs: 1,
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
                            position: 4,
                            call: 'SMALL',
                            bombs: 0,
                        },
                    ],
                },
            ],
        });
        expect(JSON.parse(mock.history.post[0]!.data)).toEqual({
            beschiss: false,
            teams: [
                {
                    baseScore: 60,
                    seats: [
                        { playerId: 'player-1', position: 1, call: 'GRAND', bombs: 0 },
                        { guestName: 'Gerd', position: 3, call: 'NONE', bombs: 1 },
                    ],
                },
                {
                    baseScore: 40,
                    seats: [
                        { playerId: 'player-2', position: 2, call: 'NONE', bombs: 0 },
                        { playerId: 'player-3', position: 4, call: 'SMALL', bombs: 0 },
                    ],
                },
            ],
        });
    });

    it('rejects a malformed stored Game at the zod boundary', async () => {
        mock.onPost('/api/circles/mittag-runde/tichu/games').reply(201, {
            playId: 'play-8',
            startedAt: '2026-11-29T19:30:00Z',
            beschiss: false,
            teams: [{ baseScore: 60, score: 'many', seats: [] }],
        });

        await expect(TichuGamesRepository.record('mittag-runde', input)).rejects.toThrow();
    });
});
