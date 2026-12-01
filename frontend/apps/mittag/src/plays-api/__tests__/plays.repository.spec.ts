import MockAdapter from 'axios-mock-adapter';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { PlaysRepository } from '@/plays-api/plays.repository.ts';
import { apiClient } from '@/shared/api/api-client.ts';

describe('PlaysRepository', () => {
    let mock: MockAdapter;

    beforeEach(() => {
        mock = new MockAdapter(apiClient);
    });

    afterEach(() => {
        mock.restore();
    });

    it('reads the latest Play of a Game Type by the encoded slug and maps its seats, guests included', async () => {
        mock.onGet('/api/circles/my%20circle/plays/latest', {
            params: { gameType: 'TICHU' },
        }).reply(200, {
            playId: 'play-7',
            startedAt: '2026-11-29T19:30:00Z',
            lastActivityAt: '2026-11-29T20:05:00Z',
            participants: [
                { seat: 0, playerId: 'player-1', name: 'Anna', guestName: null },
                { seat: 1, playerId: null, name: null, guestName: 'Gerd' },
                { seat: 2, playerId: 'player-2', name: 'Ben', guestName: null },
                { seat: 3, playerId: 'player-3', name: 'Carl', guestName: null },
            ],
        });

        await expect(PlaysRepository.latest('my circle', 'TICHU')).resolves.toEqual({
            playId: 'play-7',
            startedAt: new Date('2026-11-29T19:30:00Z'),
            lastActivityAt: new Date('2026-11-29T20:05:00Z'),
            participants: [
                {
                    seat: 0,
                    participant: { kind: 'player', playerId: 'player-1', name: 'Anna' },
                },
                { seat: 1, participant: { kind: 'guest', name: 'Gerd' } },
                {
                    seat: 2,
                    participant: { kind: 'player', playerId: 'player-2', name: 'Ben' },
                },
                {
                    seat: 3,
                    participant: { kind: 'player', playerId: 'player-3', name: 'Carl' },
                },
            ],
        });
        expect(mock.history.get[0]!.url).toBe('/api/circles/my%20circle/plays/latest');
        expect(mock.history.get[0]!.params).toEqual({ gameType: 'TICHU' });
    });

    it('answers null when the Circle has no Play of that Game Type (204 with an empty body)', async () => {
        mock.onGet('/api/circles/mittag-runde/plays/latest').reply(204, '');

        await expect(PlaysRepository.latest('mittag-runde', 'TICHU')).resolves.toBeNull();
    });

    it('rejects a malformed Play at the zod boundary', async () => {
        mock.onGet('/api/circles/mittag-runde/plays/latest').reply(200, {
            playId: 'play-8',
            startedAt: 'yesterday',
            lastActivityAt: 'yesterday',
            participants: [{ seat: 0, playerId: 7, name: null, guestName: null }],
        });

        await expect(PlaysRepository.latest('mittag-runde', 'TICHU')).rejects.toThrow();
    });

    it('reads the recent Plays of a Circle by the encoded slug and maps each, keeping an unknown Game Type', async () => {
        mock.onGet('/api/circles/my%20circle/plays/recent').reply(200, [
            {
                playId: 'play-7',
                gameType: 'TICHU',
                startedAt: '2026-11-29T19:30:00Z',
                lastActivityAt: '2026-11-29T20:05:00Z',
                participants: [{ seat: 0, playerId: 'player-1', name: 'Anna', guestName: null }],
                details: { beschiss: false, teams: [] },
            },
            {
                playId: 'play-8',
                gameType: 'MAHJONG',
                startedAt: '2026-11-29T20:00:00Z',
                lastActivityAt: '2026-11-29T20:00:00Z',
                participants: [{ seat: 0, playerId: null, name: null, guestName: 'Gerd' }],
                details: null,
            },
        ]);

        await expect(PlaysRepository.recent('my circle')).resolves.toEqual([
            {
                playId: 'play-7',
                gameType: 'TICHU',
                startedAt: new Date('2026-11-29T19:30:00Z'),
                lastActivityAt: new Date('2026-11-29T20:05:00Z'),
                participants: [
                    {
                        seat: 0,
                        participant: { kind: 'player', playerId: 'player-1', name: 'Anna' },
                    },
                ],
                details: { beschiss: false, teams: [] },
            },
            {
                playId: 'play-8',
                gameType: 'MAHJONG',
                startedAt: new Date('2026-11-29T20:00:00Z'),
                lastActivityAt: new Date('2026-11-29T20:00:00Z'),
                participants: [{ seat: 0, participant: { kind: 'guest', name: 'Gerd' } }],
                details: null,
            },
        ]);
        expect(mock.history.get[0]!.url).toBe('/api/circles/my%20circle/plays/recent');
    });

    it('reads the running Plays of a Circle by the encoded slug and maps each, its Match details kept as they came', async () => {
        mock.onGet('/api/circles/my%20circle/plays/running').reply(200, [
            {
                playId: 'play-9',
                gameType: 'TICHU',
                startedAt: '2026-11-30T18:00:00Z',
                lastActivityAt: '2026-11-30T19:45:00Z',
                participants: [{ seat: 0, playerId: 'player-1', name: 'Anna', guestName: null }],
                details: {
                    kind: 'MATCH',
                    target: 500,
                    status: 'RUNNING',
                    winningSide: null,
                    totals: [620, 480],
                    gameCount: 2,
                },
            },
        ]);

        await expect(PlaysRepository.running('my circle')).resolves.toEqual([
            {
                playId: 'play-9',
                gameType: 'TICHU',
                startedAt: new Date('2026-11-30T18:00:00Z'),
                lastActivityAt: new Date('2026-11-30T19:45:00Z'),
                participants: [
                    {
                        seat: 0,
                        participant: { kind: 'player', playerId: 'player-1', name: 'Anna' },
                    },
                ],
                details: {
                    kind: 'MATCH',
                    target: 500,
                    status: 'RUNNING',
                    winningSide: null,
                    totals: [620, 480],
                    gameCount: 2,
                },
            },
        ]);
        expect(mock.history.get[0]!.url).toBe('/api/circles/my%20circle/plays/running');
    });

    it('answers an empty list when the Circle has no recent Plays', async () => {
        mock.onGet('/api/circles/mittag-runde/plays/recent').reply(200, []);

        await expect(PlaysRepository.recent('mittag-runde')).resolves.toEqual([]);
    });
});
