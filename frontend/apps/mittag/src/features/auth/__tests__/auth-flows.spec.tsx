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
const owner = { id: 'owner-1', email: 'owner@example.com', role: 'OWNER' as const };

const noSession = () =>
    new ApiError({ code: 'UNAUTHENTICATED', status: 401, field: null, message: 'no session' });

const CIRCLE_ENTRY =
    'Am Tisch? Gib die Adresse deiner Gruppe ein, um zu ihrer Anmeldung zu kommen.';
const EMPTY_CIRCLES = 'Noch keine Gruppen.';

async function fillCredentials(email: string, password: string) {
    await userEvent.type(await screen.findByLabelText('E-Mail'), email);
    await userEvent.type(await screen.findByLabelText('Passwort'), password);
    await userEvent.click(screen.getByRole('button', { name: 'Anmelden' }));
}

describe('mittag owner login flows', () => {
    beforeEach(() => {
        vi.resetAllMocks();
        auth.session.mockRejectedValue(noSession());
        circles.list.mockResolvedValue([]);
    });

    it('shows the login form and the Circle address to a visitor on the home page', async () => {
        renderApp('/');

        expect(await screen.findByLabelText('E-Mail')).toBeInTheDocument();
        expect(screen.getByLabelText('Passwort')).toBeInTheDocument();
        expect(screen.getByText(CIRCLE_ENTRY)).toBeInTheDocument();
        expect(screen.getByLabelText('Adresse')).toBeInTheDocument();
    });

    it('offers the Circle address next to the account sign-in on the login page too', async () => {
        renderApp('/login');

        expect(await screen.findByLabelText('E-Mail')).toBeInTheDocument();
        expect(screen.getByText(CIRCLE_ENTRY)).toBeInTheDocument();
        expect(screen.getByLabelText('Adresse')).toBeInTheDocument();
    });

    it('keeps the login form on the login page even when an Owner is signed in', async () => {
        auth.session.mockResolvedValue(owner);
        renderApp('/login');

        expect(await screen.findByLabelText('E-Mail')).toBeInTheDocument();
        expect(screen.queryByRole('heading', { name: 'Gruppen' })).not.toBeInTheDocument();
    });

    it('shows the Circle list shell and the account menu after signing in on the home page', async () => {
        auth.login.mockResolvedValue(owner);
        renderApp('/');

        await fillCredentials('owner@example.com', 'correct-password');

        expect(await screen.findByRole('heading', { name: 'Gruppen' })).toBeInTheDocument();
        expect(await screen.findByText(EMPTY_CIRCLES)).toBeInTheDocument();

        await userEvent.click(screen.getByRole('button', { name: 'Konto' }));
        expect(screen.getByRole('menuitem', { name: 'Abmelden' })).toBeInTheDocument();
    });

    it('renders the Circle list shell directly for an Owner session', async () => {
        auth.session.mockResolvedValue(owner);
        renderApp('/');

        expect(await screen.findByRole('heading', { name: 'Gruppen' })).toBeInTheDocument();
        expect(screen.queryByLabelText('E-Mail')).not.toBeInTheDocument();
    });

    it('shows a localized message for invalid credentials', async () => {
        auth.login.mockRejectedValue(
            new ApiError({
                code: 'INVALID_CREDENTIALS',
                status: 401,
                field: null,
                message: 'nope',
            }),
        );
        renderApp('/');

        await fillCredentials('owner@example.com', 'wrong-password');

        expect(await screen.findByText('E-Mail oder Passwort ist falsch.')).toBeInTheDocument();
    });

    it('shows a localized message when sign-in is rate limited', async () => {
        auth.login.mockRejectedValue(
            new ApiError({
                code: 'TOO_MANY_ATTEMPTS',
                status: 429,
                field: null,
                message: 'slow down',
            }),
        );
        renderApp('/login');

        await fillCredentials('owner@example.com', 'wrong-password');

        expect(
            await screen.findByText(
                'Zu viele fehlgeschlagene Anmeldeversuche. Bitte in ein paar Minuten erneut versuchen.',
            ),
        ).toBeInTheDocument();
    });

    it('validates empty fields before submitting', async () => {
        renderApp('/login');

        await userEvent.click(await screen.findByRole('button', { name: 'Anmelden' }));

        expect(await screen.findByText('E-Mail ist erforderlich.')).toBeInTheDocument();
        expect(screen.getByText('Passwort ist erforderlich.')).toBeInTheDocument();
        expect(auth.login).not.toHaveBeenCalled();
    });

    it('logs out from the account menu and shows the login form again', async () => {
        auth.session.mockResolvedValue(owner);
        auth.logout.mockResolvedValue(undefined);
        renderApp('/');

        expect(await screen.findByRole('heading', { name: 'Gruppen' })).toBeInTheDocument();
        await userEvent.click(screen.getByRole('button', { name: 'Konto' }));
        await userEvent.click(screen.getByRole('menuitem', { name: 'Abmelden' }));

        expect(await screen.findByLabelText('E-Mail')).toBeInTheDocument();
        expect(screen.getByText(CIRCLE_ENTRY)).toBeInTheDocument();
        expect(auth.logout).toHaveBeenCalledTimes(1);
    });
});
