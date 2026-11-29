import MockAdapter from 'axios-mock-adapter';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { PlayersRepository } from '@/players-api/players.repository.ts';
import { ApiError } from '@/shared/api/api-error.ts';
import { apiClient } from '@/shared/api/api-client.ts';

describe('PlayersRepository', () => {
    let mock: MockAdapter;

    beforeEach(() => {
        mock = new MockAdapter(apiClient);
    });

    afterEach(() => {
        mock.restore();
    });

    it('lists the Players of a Circle by its encoded slug and maps each to the domain model', async () => {
        mock.onGet('/api/circles/my%20circle/players').reply(200, {
            players: [
                { id: 'player-1', name: 'Anna' },
                { id: 'player-2', name: 'Tom Kraus' },
            ],
        });

        await expect(PlayersRepository.list('my circle')).resolves.toEqual([
            { id: 'player-1', name: 'Anna' },
            { id: 'player-2', name: 'Tom Kraus' },
        ]);
        expect(mock.history.get[0]!.url).toBe('/api/circles/my%20circle/players');
    });

    it('adds a Player to a Circle with the name as payload and maps the created Player', async () => {
        mock.onPost('/api/circles/mittag-runde/players').reply(201, {
            id: 'player-3',
            name: 'Lena',
        });

        await expect(PlayersRepository.add('mittag-runde', 'Lena')).resolves.toEqual({
            id: 'player-3',
            name: 'Lena',
        });
        expect(JSON.parse(mock.history.post[0]!.data)).toEqual({ name: 'Lena' });
    });

    it('rejects a malformed Player list at the zod boundary', async () => {
        mock.onGet('/api/circles/mittag-runde/players').reply(200, {
            players: [{ id: 7, name: null }],
        });

        await expect(PlayersRepository.list('mittag-runde')).rejects.toThrow();
    });

    it('surfaces a taken name as a PLAYER_NAME_TAKEN ApiError anchored to the name field', async () => {
        mock.onPost('/api/circles/mittag-runde/players').reply(409, {
            status: 409,
            code: 'PLAYER_NAME_TAKEN',
            field: 'name',
            detail: 'name is already taken',
        });

        const error = await PlayersRepository.add('mittag-runde', 'Anna').catch((e: unknown) => e);

        expect(error).toBeInstanceOf(ApiError);
        expect((error as ApiError).code).toBe('PLAYER_NAME_TAKEN');
        expect((error as ApiError).field).toBe('name');
    });
});
