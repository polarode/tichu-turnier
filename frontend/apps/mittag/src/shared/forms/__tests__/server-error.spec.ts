import { describe, expect, it, vi } from 'vitest';
import type { UseFormSetError } from 'react-hook-form';

import { ApiError } from '@/shared/api/api-error.ts';
import { applyServerError } from '@/shared/forms/server-error.ts';
import type { I18n } from '@/shared/i18n/i18n.context.tsx';

interface Values {
    name: string;
    slug: string;
    password: string;
}

/** The translator returns the catalog key, so the assertions name the key directly. */
const t = ((key: string) => key) as unknown as I18n['t'];

const anchors = {
    fields: { name: 'name', slug: 'slug', password: 'password' } as const,
    codes: { INVALID_CREDENTIALS: 'password' } as const,
};

function apiError(init: Partial<ConstructorParameters<typeof ApiError>[0]>) {
    return new ApiError({
        code: 'INVALID_INPUT',
        status: 400,
        field: null,
        message: 'rejected',
        ...init,
    });
}

describe('applyServerError', () => {
    it('lands a field-anchored problem at its input', () => {
        const setError = vi.fn() as unknown as UseFormSetError<Values>;

        const message = applyServerError(
            setError,
            apiError({ code: 'SLUG_TAKEN', status: 409, field: 'slug' }),
            t,
            anchors,
        );

        expect(setError).toHaveBeenCalledWith('slug', {
            type: 'server',
            message: 'error.slugTaken',
        });
        expect(message).toBe('error.slugTaken');
    });

    it('lands a problem whose code is anchored to an input at that input', () => {
        const setError = vi.fn() as unknown as UseFormSetError<Values>;

        applyServerError(
            setError,
            apiError({ code: 'INVALID_CREDENTIALS', status: 401 }),
            t,
            anchors,
        );

        expect(setError).toHaveBeenCalledWith('password', {
            type: 'server',
            message: 'error.invalidCredentials',
        });
    });

    it('falls back to the form-level root when the field is not anchored', () => {
        const setError = vi.fn() as unknown as UseFormSetError<Values>;

        applyServerError(
            setError,
            apiError({ code: 'INVALID_INPUT', field: 'unknownField' }),
            t,
            anchors,
        );

        expect(setError).toHaveBeenCalledWith('root', {
            type: 'server',
            message: 'error.invalidInput',
        });
    });

    it('puts an unanchored failure at the root and localizes an unexpected error to unknown', () => {
        const setError = vi.fn() as unknown as UseFormSetError<Values>;

        const message = applyServerError(setError, new Error('network down'), t);

        expect(setError).toHaveBeenCalledWith('root', {
            type: 'server',
            message: 'error.unknown',
        });
        expect(message).toBe('error.unknown');
    });
});
