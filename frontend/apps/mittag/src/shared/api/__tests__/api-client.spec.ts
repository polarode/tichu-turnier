import MockAdapter from 'axios-mock-adapter';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { ApiError, UNKNOWN_ERROR_CODE } from '@/shared/api/api-error.ts';
import { apiClient } from '@/shared/api/api-client.ts';

describe('apiClient', () => {
    let mock: MockAdapter;

    beforeEach(() => {
        mock = new MockAdapter(apiClient);
    });

    afterEach(() => {
        mock.restore();
    });

    it('sends the httpOnly session cookie', () => {
        expect(apiClient.defaults.withCredentials).toBe(true);
    });

    it('uses a same-origin base so requests stay on the serving host', () => {
        expect(apiClient.defaults.baseURL).toBe('/');
    });

    it('maps a problem response to a typed ApiError with its code', async () => {
        mock.onPost('/api/auth/login').reply(401, {
            status: 401,
            code: 'UNAUTHENTICATED',
            detail: 'sign in first',
        });

        const error = await apiClient.post('/api/auth/login').catch((e: unknown) => e);

        expect(error).toBeInstanceOf(ApiError);
        expect((error as ApiError).code).toBe('UNAUTHENTICATED');
        expect((error as ApiError).status).toBe(401);
    });

    it('keeps the field anchor from a problem response', async () => {
        mock.onPost('/api/games').reply(400, {
            status: 400,
            code: 'INVALID_INPUT',
            detail: 'name is blank',
            field: 'name',
        });

        const error = await apiClient.post('/api/games').catch((e: unknown) => e);

        expect((error as ApiError).field).toBe('name');
    });

    it('maps an unrecognized code and a non-problem body to UNKNOWN', async () => {
        mock.onGet('/api/unknown-code').reply(500, { code: 'BRAND_NEW' });
        mock.onGet('/api/not-a-problem').reply(502, '<html>bad gateway</html>');

        const first = await apiClient.get('/api/unknown-code').catch((e: unknown) => e);
        const second = await apiClient.get('/api/not-a-problem').catch((e: unknown) => e);

        expect((first as ApiError).code).toBe(UNKNOWN_ERROR_CODE);
        expect((first as ApiError).status).toBe(500);
        expect((second as ApiError).code).toBe(UNKNOWN_ERROR_CODE);
        expect((second as ApiError).status).toBe(502);
    });

    it('maps a network failure without a response to UNKNOWN with a null status', async () => {
        mock.onGet('/api/offline').networkError();

        const error = await apiClient.get('/api/offline').catch((e: unknown) => e);

        expect(error).toBeInstanceOf(ApiError);
        expect((error as ApiError).code).toBe(UNKNOWN_ERROR_CODE);
        expect((error as ApiError).status).toBeNull();
    });

    it('returns successful responses untouched', async () => {
        mock.onGet('/api/ping').reply(200, { ok: true });

        const response = await apiClient.get<{ ok: boolean }>('/api/ping');

        expect(response.data).toEqual({ ok: true });
    });
});
