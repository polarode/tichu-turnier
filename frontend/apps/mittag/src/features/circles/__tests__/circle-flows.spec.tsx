import { screen, waitFor } from '@testing-library/react';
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
        rename: vi.fn(),
        setSharedLoginPassword: vi.fn(),
    },
}));

const auth = vi.mocked(AuthRepository);
const circles = vi.mocked(CirclesRepository);
const owner = { id: 'owner-1', email: 'owner@example.com', role: 'OWNER' as const };

const EMPTY_CIRCLES = 'Noch keine Gruppen.';

describe('mittag circle flows', () => {
    beforeEach(() => {
        vi.resetAllMocks();
        auth.session.mockResolvedValue(owner);
    });

    describe('Circle list on the home page', () => {
        it('lists the Owner Circles as links to their home and offers a new Circle', async () => {
            circles.list.mockResolvedValue([
                { id: 'c-1', slug: 'freitagsrunde', name: 'Freitagsrunde' },
            ]);
            renderApp('/');

            expect(await screen.findByRole('link', { name: 'Freitagsrunde' })).toHaveAttribute(
                'href',
                '/c/freitagsrunde',
            );
            expect(screen.getByRole('link', { name: 'Neue Gruppe' })).toHaveAttribute(
                'href',
                '/circles/new',
            );
        });

        it('does not claim the list is empty while the Circles are still loading', async () => {
            circles.list.mockReturnValue(new Promise(() => {}));
            renderApp('/');

            expect(await screen.findByText('Lädt…')).toBeInTheDocument();
            expect(screen.queryByText(EMPTY_CIRCLES)).not.toBeInTheDocument();
        });

        it('shows the empty text when the Owner has no Circles yet', async () => {
            circles.list.mockResolvedValue([]);
            renderApp('/');

            expect(await screen.findByText(EMPTY_CIRCLES)).toBeInTheDocument();
            expect(screen.queryByRole('link', { name: 'Freitagsrunde' })).not.toBeInTheDocument();
        });
    });

    describe('create form', () => {
        it('sends a visitor who is not an Owner from the create form back to the home page', async () => {
            auth.session.mockRejectedValue(
                new ApiError({
                    code: 'UNAUTHENTICATED',
                    status: 401,
                    field: null,
                    message: 'no session',
                }),
            );
            const { router } = renderApp('/circles/new');

            expect(await screen.findByLabelText('E-Mail')).toBeInTheDocument();
            expect(router.state.location.pathname).toBe('/');
            expect(screen.queryByLabelText('Adresse')).not.toBeInTheDocument();
        });

        it('prefills the address from the name until the Owner edits the address', async () => {
            renderApp('/circles/new');

            const name = await screen.findByLabelText('Name');
            const address = screen.getByLabelText('Adresse');

            await userEvent.type(name, 'Freitags Runde');
            expect(address).toHaveValue('freitags-runde');

            await userEvent.clear(address);
            await userEvent.type(address, 'MEINE');
            expect(address).toHaveValue('meine');

            await userEvent.type(name, ' Nord');
            expect(address).toHaveValue('meine');
        });

        it('creates the Circle with the typed values and opens its home', async () => {
            circles.create.mockResolvedValue({
                id: 'c-1',
                slug: 'freitags-runde',
                name: 'Freitags Runde',
            });
            const { router } = renderApp('/circles/new');

            await userEvent.type(await screen.findByLabelText('Name'), 'Freitags Runde');
            await userEvent.type(screen.getByLabelText('Passwort'), 'geheim-geheim');
            await userEvent.click(screen.getByRole('button', { name: 'Erstellen' }));

            await waitFor(() => {
                expect(router.state.location.pathname).toBe('/c/freitags-runde');
            });
            expect(circles.create).toHaveBeenCalledWith({
                name: 'Freitags Runde',
                slug: 'freitags-runde',
                password: 'geheim-geheim',
            });
        });

        it('shows a taken address at the address field', async () => {
            circles.create.mockRejectedValue(
                new ApiError({
                    code: 'SLUG_TAKEN',
                    status: 409,
                    field: 'slug',
                    message: 'taken',
                }),
            );
            renderApp('/circles/new');

            await userEvent.type(await screen.findByLabelText('Name'), 'Freitagsrunde');
            await userEvent.type(screen.getByLabelText('Passwort'), 'geheim-geheim');
            await userEvent.click(screen.getByRole('button', { name: 'Erstellen' }));

            expect(
                await screen.findByText('Diese Adresse ist schon vergeben.'),
            ).toBeInTheDocument();
            expect(screen.getByLabelText('Adresse')).toHaveAccessibleDescription(
                'Diese Adresse ist schon vergeben.',
            );
        });

        it('shows a rejected address at the address field, not as a form-level message', async () => {
            circles.create.mockRejectedValue(
                new ApiError({
                    code: 'INVALID_INPUT',
                    status: 400,
                    field: 'slug',
                    message: 'bad slug',
                }),
            );
            renderApp('/circles/new');

            await userEvent.type(await screen.findByLabelText('Name'), 'Freitagsrunde');
            await userEvent.type(screen.getByLabelText('Passwort'), 'geheim-geheim');
            await userEvent.click(screen.getByRole('button', { name: 'Erstellen' }));

            expect(await screen.findByText('Bitte die Eingaben prüfen.')).toBeInTheDocument();
            expect(screen.getByLabelText('Adresse')).toHaveAccessibleDescription(
                'Bitte die Eingaben prüfen.',
            );
        });
    });

    describe('Circle home', () => {
        it('shows the Circle name, its empty home and a settings link when the caller can manage it', async () => {
            circles.get.mockResolvedValue({
                id: 'c-1',
                slug: 'freitagsrunde',
                name: 'Freitagsrunde',
                access: 'OWNER',
            });
            renderApp('/c/freitagsrunde');

            expect(
                await screen.findByRole('heading', { name: 'Freitagsrunde' }),
            ).toBeInTheDocument();
            expect(screen.getByText('Noch nichts eingetragen.')).toBeInTheDocument();
            expect(screen.getByRole('link', { name: 'Einstellungen' })).toHaveAttribute(
                'href',
                '/c/freitagsrunde/settings',
            );
        });

        it('says the Circle was not found for an unknown address', async () => {
            circles.get.mockRejectedValue(
                new ApiError({ code: 'NOT_FOUND', status: 404, field: null, message: 'gone' }),
            );
            renderApp('/c/unbekannt');

            expect(await screen.findByRole('alert')).toHaveTextContent('Gruppe nicht gefunden');
            expect(screen.getByRole('link', { name: 'Zur Gruppenübersicht' })).toHaveAttribute(
                'href',
                '/',
            );
        });

        it('shows the sign-in form in place of the home to a visitor without a session', async () => {
            auth.session.mockRejectedValue(
                new ApiError({ code: 'UNAUTHENTICATED', status: 401, field: null, message: 'no' }),
            );
            renderApp('/c/freitagsrunde');

            expect(await screen.findByLabelText('E-Mail')).toBeInTheDocument();
            expect(
                screen.queryByText('Am Tisch? Öffne den Link deiner Gruppe.'),
            ).not.toBeInTheDocument();
            expect(circles.get).not.toHaveBeenCalled();
        });

        it('shows the Circle home after an Owner signs in on the Circle page', async () => {
            auth.session.mockRejectedValue(
                new ApiError({ code: 'UNAUTHENTICATED', status: 401, field: null, message: 'no' }),
            );
            auth.login.mockResolvedValue(owner);
            circles.get.mockResolvedValue({
                id: 'c-1',
                slug: 'freitagsrunde',
                name: 'Freitagsrunde',
                access: 'OWNER',
            });
            const { router } = renderApp('/c/freitagsrunde');

            await userEvent.type(await screen.findByLabelText('E-Mail'), 'owner@example.com');
            await userEvent.type(screen.getByLabelText('Passwort'), 'correct-password');
            await userEvent.click(screen.getByRole('button', { name: 'Anmelden' }));

            expect(
                await screen.findByRole('heading', { name: 'Freitagsrunde' }),
            ).toBeInTheDocument();
            expect(router.state.location.pathname).toBe('/c/freitagsrunde');
            expect(screen.queryByLabelText('E-Mail')).not.toBeInTheDocument();
        });
    });

    describe('Circle settings', () => {
        const manageable = {
            id: 'c-1',
            slug: 'freitagsrunde',
            name: 'Freitagsrunde',
            access: 'OWNER' as const,
        };

        it('renames the Circle from a form prefilled with its current name', async () => {
            circles.get.mockResolvedValue(manageable);
            circles.rename.mockResolvedValue({
                id: 'c-1',
                slug: 'freitagsrunde',
                name: 'Freitagsrunde Nord',
            });
            renderApp('/c/freitagsrunde/settings');

            const name = await screen.findByLabelText('Name');
            expect(name).toHaveValue('Freitagsrunde');

            await userEvent.clear(name);
            await userEvent.type(name, 'Freitagsrunde Nord');
            await userEvent.click(screen.getByRole('button', { name: 'Umbenennen' }));

            expect(await screen.findByRole('status')).toHaveTextContent('Gespeichert.');
            expect(circles.rename).toHaveBeenCalledWith('freitagsrunde', 'Freitagsrunde Nord');
        });

        it('sets a new Shared Login password from its own form', async () => {
            circles.get.mockResolvedValue(manageable);
            circles.setSharedLoginPassword.mockResolvedValue(undefined);
            renderApp('/c/freitagsrunde/settings');

            await userEvent.type(await screen.findByLabelText('Passwort'), 'neues-passwort');
            await userEvent.click(screen.getByRole('button', { name: 'Neues Passwort setzen' }));

            await waitFor(() => {
                expect(circles.setSharedLoginPassword).toHaveBeenCalledWith(
                    'freitagsrunde',
                    'neues-passwort',
                );
            });
            expect(await screen.findByText('Gespeichert.')).toBeInTheDocument();
        });

        it('refuses a password the server would refuse: 40 umlauts are 80 bytes', async () => {
            circles.get.mockResolvedValue(manageable);
            renderApp('/c/freitagsrunde/settings');

            await userEvent.type(await screen.findByLabelText('Passwort'), 'ä'.repeat(40));
            await userEvent.click(screen.getByRole('button', { name: 'Neues Passwort setzen' }));

            expect(await screen.findByLabelText('Passwort')).toHaveAccessibleDescription(
                'Das Passwort ist zu lang: höchstens 72 Zeichen, Umlaute zählen doppelt.',
            );
            expect(circles.setSharedLoginPassword).not.toHaveBeenCalled();
        });

        it('toggles the Shared Login password between hidden and shown, naming the next action', async () => {
            circles.get.mockResolvedValue(manageable);
            renderApp('/c/freitagsrunde/settings');

            expect(await screen.findByLabelText('Passwort')).toHaveAttribute('type', 'password');

            await userEvent.click(screen.getByRole('button', { name: 'Passwort anzeigen' }));
            expect(screen.getByLabelText('Passwort')).toHaveAttribute('type', 'text');

            await userEvent.click(screen.getByRole('button', { name: 'Passwort verbergen' }));
            expect(screen.getByLabelText('Passwort')).toHaveAttribute('type', 'password');
        });

        it('lands a rejected name at the name field and a rejected password at the password field', async () => {
            circles.get.mockResolvedValue(manageable);
            circles.rename.mockRejectedValue(
                new ApiError({ code: 'INVALID_INPUT', status: 400, field: 'name', message: 'x' }),
            );
            circles.setSharedLoginPassword.mockRejectedValue(
                new ApiError({
                    code: 'INVALID_INPUT',
                    status: 400,
                    field: 'password',
                    message: 'x',
                }),
            );
            renderApp('/c/freitagsrunde/settings');

            await userEvent.click(await screen.findByRole('button', { name: 'Umbenennen' }));
            expect(await screen.findByLabelText('Name')).toHaveAccessibleDescription(
                'Bitte die Eingaben prüfen.',
            );

            await userEvent.type(screen.getByLabelText('Passwort'), 'neues-passwort');
            await userEvent.click(screen.getByRole('button', { name: 'Neues Passwort setzen' }));
            expect(await screen.findByLabelText('Passwort')).toHaveAccessibleDescription(
                'Bitte die Eingaben prüfen.',
            );
        });

        it('sends a Circle without manage access back to its home', async () => {
            circles.get.mockResolvedValue({ ...manageable, access: 'SHARED_LOGIN' });
            const { router } = renderApp('/c/freitagsrunde/settings');

            await waitFor(() => {
                expect(router.state.location.pathname).toBe('/c/freitagsrunde');
            });
            expect(screen.queryByRole('button', { name: 'Umbenennen' })).not.toBeInTheDocument();
        });

        it('links back from the settings to the Circle home', async () => {
            circles.get.mockResolvedValue(manageable);
            renderApp('/c/freitagsrunde/settings');

            expect(await screen.findByRole('link', { name: 'Zurück zur Gruppe' })).toHaveAttribute(
                'href',
                '/c/freitagsrunde',
            );
        });
    });
});
