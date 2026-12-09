import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import { ApiError } from '@/shared/api/api-error.ts';
import { renderApp } from '@/test-helpers/render-app.tsx';

vi.mock('@/auth-api/auth.repository.ts', () => ({
    AuthRepository: {
        login: vi.fn(),
        session: vi.fn(),
        logout: vi.fn(),
    },
}));

vi.mock('@/circles-api/circles.repository.ts', () => ({
    CirclesRepository: {
        list: vi.fn(),
        create: vi.fn(),
        get: vi.fn(),
        login: vi.fn(),
        logout: vi.fn(),
        rename: vi.fn(),
        setSharedLoginPassword: vi.fn(),
    },
}));

const auth = vi.mocked(AuthRepository);
const circles = vi.mocked(CirclesRepository);

const noSession = () =>
    new ApiError({ code: 'UNAUTHENTICATED', status: 401, field: null, message: 'no session' });

const CIRCLE_LOGIN_HEADING = 'Gruppe öffnen';

async function enterShortName(shortName: string) {
    await userEvent.type(await screen.findByLabelText('Kürzel'), shortName);
    await userEvent.click(screen.getByRole('button', { name: 'Öffnen' }));
}

describe('mittag Circle entry from the login screen', () => {
    beforeEach(() => {
        vi.resetAllMocks();
        auth.session.mockRejectedValue(noSession());
        circles.get.mockRejectedValue(noSession());
    });

    it("opens the entered Circle's own login", async () => {
        renderApp('/');

        await enterShortName('lunch-club');

        expect(
            await screen.findByRole('heading', { name: CIRCLE_LOGIN_HEADING }),
        ).toBeInTheDocument();
        expect(circles.get).toHaveBeenCalledWith('lunch-club');
    });

    it('keeps the short name lowercase as the Circle short names are', async () => {
        renderApp('/');

        await enterShortName('Lunch-Club');

        expect(
            await screen.findByRole('heading', { name: CIRCLE_LOGIN_HEADING }),
        ).toBeInTheDocument();
        expect(circles.get).toHaveBeenCalledWith('lunch-club');
    });

    it('asks for a short name before opening anything', async () => {
        renderApp('/');

        await userEvent.click(await screen.findByRole('button', { name: 'Öffnen' }));

        expect(await screen.findByText('Kürzel ist erforderlich.')).toBeInTheDocument();
        expect(circles.get).not.toHaveBeenCalled();
    });

    it('rejects a short name no Circle can have', async () => {
        renderApp('/');

        await enterShortName('ab');

        expect(
            await screen.findByText(
                'Bitte 3 bis 40 Zeichen: Kleinbuchstaben, Ziffern oder Bindestriche.',
            ),
        ).toBeInTheDocument();
        expect(circles.get).not.toHaveBeenCalled();
    });
});
