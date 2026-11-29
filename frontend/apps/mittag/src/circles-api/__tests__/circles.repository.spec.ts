import MockAdapter from 'axios-mock-adapter';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import { ApiError } from '@/shared/api/api-error.ts';
import { apiClient } from '@/shared/api/api-client.ts';

const circleDto = { id: 'circle-1', slug: 'mittag-runde', name: 'Mittag Runde' };

describe('CirclesRepository', () => {
    let mock: MockAdapter;

    beforeEach(() => {
        mock = new MockAdapter(apiClient);
    });

    afterEach(() => {
        mock.restore();
    });

    it('lists the Circles and maps each to the domain model', async () => {
        mock.onGet('/api/circles').reply(200, [
            circleDto,
            { id: 'circle-2', slug: 'bueroe-crew', name: 'Büro Crew' },
        ]);

        await expect(CirclesRepository.list()).resolves.toEqual([
            { id: 'circle-1', slug: 'mittag-runde', name: 'Mittag Runde' },
            { id: 'circle-2', slug: 'bueroe-crew', name: 'Büro Crew' },
        ]);
    });

    it('creates a Circle with name, slug and password and maps the result', async () => {
        mock.onPost('/api/circles').reply(201, circleDto);

        const circle = await CirclesRepository.create({
            name: 'Mittag Runde',
            slug: 'mittag-runde',
            password: 'geheim-123',
        });

        expect(circle).toEqual({ id: 'circle-1', slug: 'mittag-runde', name: 'Mittag Runde' });
        expect(JSON.parse(mock.history.post[0]!.data)).toEqual({
            name: 'Mittag Runde',
            slug: 'mittag-runde',
            password: 'geheim-123',
        });
    });

    it('surfaces a taken slug as a SLUG_TAKEN ApiError anchored to the slug field', async () => {
        mock.onPost('/api/circles').reply(409, {
            status: 409,
            code: 'SLUG_TAKEN',
            field: 'slug',
            detail: 'slug is already taken',
        });

        const error = await CirclesRepository.create({
            name: 'Mittag Runde',
            slug: 'mittag-runde',
            password: 'geheim-123',
        }).catch((e: unknown) => e);

        expect(error).toBeInstanceOf(ApiError);
        expect((error as ApiError).code).toBe('SLUG_TAKEN');
        expect((error as ApiError).field).toBe('slug');
    });

    it('reads one Circle with the access the caller has to it', async () => {
        mock.onGet('/api/circles/mittag-runde').reply(200, {
            ...circleDto,
            access: 'CIRCLE_ADMIN',
        });

        await expect(CirclesRepository.get('mittag-runde')).resolves.toEqual({
            id: 'circle-1',
            slug: 'mittag-runde',
            name: 'Mittag Runde',
            access: 'CIRCLE_ADMIN',
        });
    });

    it('opens a Circle with its password as a Shared Login and maps the view it answers', async () => {
        mock.onPost('/api/circles/mittag-runde/login').reply(200, {
            ...circleDto,
            access: 'SHARED_LOGIN',
        });

        await expect(CirclesRepository.login('mittag-runde', 'geheim-123')).resolves.toEqual({
            id: 'circle-1',
            slug: 'mittag-runde',
            name: 'Mittag Runde',
            access: 'SHARED_LOGIN',
        });
        expect(JSON.parse(mock.history.post[0]!.data)).toEqual({ password: 'geheim-123' });
    });

    it('ends the Shared Login of one Circle with a POST to its logout', async () => {
        mock.onPost('/api/circles/mittag-runde/logout').reply(204);

        await expect(CirclesRepository.logout('mittag-runde')).resolves.toBeUndefined();
        expect(mock.history.post[0]!.url).toBe('/api/circles/mittag-runde/logout');
    });

    it('encodes the slug in the Circle URL', async () => {
        mock.onGet('/api/circles/my%20circle').reply(200, { ...circleDto, access: 'OWNER' });

        await CirclesRepository.get('my circle');

        expect(mock.history.get[0]!.url).toBe('/api/circles/my%20circle');
    });

    it('renames a Circle by its slug and maps the result', async () => {
        mock.onPatch('/api/circles/mittag-runde').reply(200, {
            ...circleDto,
            name: 'Mittagsrunde',
        });

        const circle = await CirclesRepository.rename('mittag-runde', 'Mittagsrunde');

        expect(circle.name).toBe('Mittagsrunde');
        expect(JSON.parse(mock.history.patch[0]!.data)).toEqual({ name: 'Mittagsrunde' });
    });

    it('sets a new Shared Login password with a PUT and resolves without a body', async () => {
        mock.onPut('/api/circles/mittag-runde/shared-login').reply(204);

        await expect(
            CirclesRepository.setSharedLoginPassword('mittag-runde', 'neues-pw-123'),
        ).resolves.toBeUndefined();
        expect(JSON.parse(mock.history.put[0]!.data)).toEqual({ password: 'neues-pw-123' });
    });

    it('rejects a malformed Circle body at the zod boundary', async () => {
        mock.onGet('/api/circles').reply(200, [{ id: 1, slug: null, name: 'x' }]);

        await expect(CirclesRepository.list()).rejects.toThrow();
    });
});
