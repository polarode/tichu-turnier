import { describe, expect, it } from 'vitest';

import { accountDtoToDomain, credentialsToDto } from '@/auth-api/mappers/auth.mapper.ts';

describe('accountDtoToDomain', () => {
    it('maps an account DTO to the domain model', () => {
        const account = accountDtoToDomain({
            id: 'account-1',
            email: 'organizer@example.com',
            role: 'OWNER',
        });

        expect(account).toEqual({ id: 'account-1', email: 'organizer@example.com', role: 'OWNER' });
    });
});

describe('credentialsToDto', () => {
    it('maps domain credentials to the wire payload', () => {
        expect(credentialsToDto({ email: 'organizer@example.com', password: 's3cret-pw' })).toEqual(
            { email: 'organizer@example.com', password: 's3cret-pw' },
        );
    });
});
