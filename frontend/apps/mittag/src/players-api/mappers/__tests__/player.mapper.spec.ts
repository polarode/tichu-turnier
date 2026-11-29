import { describe, expect, it } from 'vitest';

import { newPlayerToDto, playerDtoToDomain } from '@/players-api/mappers/player.mapper.ts';

describe('playerDtoToDomain', () => {
    it('maps a Player DTO to the domain model', () => {
        expect(playerDtoToDomain({ id: 'player-1', name: 'Tom Kraus' })).toEqual({
            id: 'player-1',
            name: 'Tom Kraus',
        });
    });
});

describe('newPlayerToDto', () => {
    it('maps a new Player name to the wire payload', () => {
        expect(newPlayerToDto('Tom Kraus')).toEqual({ name: 'Tom Kraus' });
    });
});
