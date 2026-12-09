import { vi } from 'vitest';

import { ApiError } from '@/shared/api/api-error.ts';

/**
 * Stand-in for the auth repository in specs that render the app signed out. Nobody is signed in:
 * the home page renders the Circle's address form and the header the sign-in icon. Use it as
 * `vi.mock('@/auth-api/auth.repository.ts', () => import('@/test-helpers/signed-out-auth-repository.ts'))`.
 */
export const AuthRepository = {
    login: vi.fn(),
    logout: vi.fn(),
    session: vi.fn().mockRejectedValue(
        new ApiError({
            code: 'UNAUTHENTICATED',
            status: 401,
            field: null,
            message: 'no session',
        }),
    ),
};
