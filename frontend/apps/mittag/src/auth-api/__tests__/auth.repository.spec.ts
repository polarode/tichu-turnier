import MockAdapter from 'axios-mock-adapter';
import { QueryClient } from '@tanstack/react-query';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import { sessionQueryOptions } from '@/features/auth/hooks/auth-queries.hook.ts';
import { ApiError } from '@/shared/api/api-error.ts';
import { apiClient } from '@/shared/api/api-client.ts';

const accountDto = { id: 'account-1', email: 'organizer@example.com', role: 'OWNER' };

describe('AuthRepository', () => {
    let mock: MockAdapter;

    beforeEach(() => {
        mock = new MockAdapter(apiClient);
    });

    afterEach(() => {
        mock.restore();
    });

    it('logs in with the credentials and maps the account to the domain', async () => {
        mock.onPost('/api/auth/login').reply(200, accountDto);

        const account = await AuthRepository.login({
            email: 'organizer@example.com',
            password: 's3cret-pw',
        });

        expect(account).toEqual({
            id: 'account-1',
            email: 'organizer@example.com',
            role: 'OWNER',
        });
        expect(JSON.parse(mock.history.post[0]!.data)).toEqual({
            email: 'organizer@example.com',
            password: 's3cret-pw',
        });
    });

    it('reads the current session and maps the account to the domain', async () => {
        mock.onGet('/api/auth/session').reply(200, accountDto);

        await expect(AuthRepository.session()).resolves.toEqual({
            id: 'account-1',
            email: 'organizer@example.com',
            role: 'OWNER',
        });
    });

    it('surfaces an UNAUTHENTICATED session as a typed ApiError', async () => {
        mock.onGet('/api/auth/session').reply(401, {
            status: 401,
            code: 'UNAUTHENTICATED',
            detail: 'sign in first',
        });

        const error = await AuthRepository.session().catch((e: unknown) => e);

        expect(error).toBeInstanceOf(ApiError);
        expect((error as ApiError).code).toBe('UNAUTHENTICATED');
    });

    it('turns a 401 session into null when the session query fetches', async () => {
        mock.onGet('/api/auth/session').reply(401, {
            status: 401,
            code: 'UNAUTHENTICATED',
            detail: 'sign in first',
        });

        const session = await new QueryClient().fetchQuery(sessionQueryOptions);

        expect(session).toBeNull();
    });

    it('surfaces the backend error code of a failed login as a typed ApiError', async () => {
        mock.onPost('/api/auth/login').reply(401, {
            status: 401,
            code: 'INVALID_CREDENTIALS',
            detail: 'email or password is wrong',
        });

        const error = await AuthRepository.login({
            email: 'organizer@example.com',
            password: 'wrong',
        }).catch((e: unknown) => e);

        expect(error).toBeInstanceOf(ApiError);
        expect((error as ApiError).code).toBe('INVALID_CREDENTIALS');
    });

    it('rejects a malformed account body at the zod boundary', async () => {
        mock.onGet('/api/auth/session').reply(200, { id: 1, email: null });

        await expect(AuthRepository.session()).rejects.toThrow();
    });

    it('logs out with a POST and resolves without a response body', async () => {
        mock.onPost('/api/auth/logout').reply(204);

        await expect(AuthRepository.logout()).resolves.toBeUndefined();
        expect(mock.history.post).toHaveLength(1);
    });
});
