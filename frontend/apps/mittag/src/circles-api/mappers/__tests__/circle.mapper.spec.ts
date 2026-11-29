import { describe, expect, it } from 'vitest';

import {
    circleDtoToDomain,
    circleViewDtoToDomain,
    newCircleToDto,
} from '@/circles-api/mappers/circle.mapper.ts';

describe('circleDtoToDomain', () => {
    it('maps a Circle DTO to the domain model', () => {
        expect(
            circleDtoToDomain({ id: 'circle-1', slug: 'mittag-runde', name: 'Mittag Runde' }),
        ).toEqual({ id: 'circle-1', slug: 'mittag-runde', name: 'Mittag Runde' });
    });
});

describe('circleViewDtoToDomain', () => {
    it('maps a Circle view DTO, keeping the access level', () => {
        expect(
            circleViewDtoToDomain({
                id: 'circle-1',
                slug: 'mittag-runde',
                name: 'Mittag Runde',
                access: 'SHARED_LOGIN',
            }),
        ).toEqual({
            id: 'circle-1',
            slug: 'mittag-runde',
            name: 'Mittag Runde',
            access: 'SHARED_LOGIN',
        });
    });
});

describe('newCircleToDto', () => {
    it('maps a new Circle to the wire payload', () => {
        expect(
            newCircleToDto({ name: 'Mittag Runde', slug: 'mittag-runde', password: 'geheim-123' }),
        ).toEqual({ name: 'Mittag Runde', slug: 'mittag-runde', password: 'geheim-123' });
    });
});
