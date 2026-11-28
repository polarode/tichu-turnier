import { describe, expect, it } from 'vitest';

import { ApiError, UNKNOWN_ERROR_CODE } from '@/shared/api/api-error.ts';

describe('ApiError.fromProblem', () => {
    it('carries the stable code, status, field and message', () => {
        const error = ApiError.fromProblem(
            {
                status: 409,
                code: 'INVALID_INPUT',
                detail: 'name is blank',
                field: 'name',
            },
            400,
        );

        expect(error).toBeInstanceOf(ApiError);
        expect(error.code).toBe('INVALID_INPUT');
        expect(error.status).toBe(400);
        expect(error.field).toBe('name');
        expect(error.message).toBe('name is blank');
    });

    it('falls back to UNKNOWN for an unrecognized code while keeping the status', () => {
        const error = ApiError.fromProblem({ status: 500, code: 'SOMETHING_NEW' }, 500);

        expect(error.code).toBe(UNKNOWN_ERROR_CODE);
        expect(error.status).toBe(500);
        expect(error.field).toBeNull();
    });

    it('prefers the transport status over the problem status', () => {
        const error = ApiError.fromProblem({ status: 418, code: 'NOT_FOUND' }, 404);

        expect(error.status).toBe(404);
    });

    it('leaves field null when the problem is not field-anchored', () => {
        const error = ApiError.fromProblem({ code: 'NOT_FOUND', detail: 'gone' }, 404);

        expect(error.field).toBeNull();
    });
});
