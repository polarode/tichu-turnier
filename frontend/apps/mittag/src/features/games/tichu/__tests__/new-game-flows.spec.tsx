import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import { PlayersRepository } from '@/players-api/players.repository.ts';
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

vi.mock('@/players-api/players.repository.ts', () => ({
    PlayersRepository: {
        list: vi.fn(),
        add: vi.fn(),
    },
}));

const auth = vi.mocked(AuthRepository);
const circles = vi.mocked(CirclesRepository);
const players = vi.mocked(PlayersRepository);

const noSession = () =>
    new ApiError({ code: 'UNAUTHENTICATED', status: 401, field: null, message: 'no session' });

const shared = {
    id: 'c-1',
    slug: 'freitagsrunde',
    name: 'Freitagsrunde',
    access: 'SHARED_LOGIN' as const,
};

describe('mittag new game flows', () => {
    beforeEach(() => {
        vi.resetAllMocks();
        auth.session.mockRejectedValue(noSession());
        players.list.mockResolvedValue([]);
    });

    describe('Circle home and New Game screen', () => {
        it('opens the New Game screen from a big link on the Circle home', async () => {
            circles.get.mockResolvedValue(shared);
            renderApp('/c/freitagsrunde');

            const link = await screen.findByRole('link', { name: 'Neues Spiel' });
            expect(link).toHaveAttribute('href', '/c/freitagsrunde/tichu/new');

            await userEvent.click(link);

            expect(await screen.findByRole('heading', { name: 'Neues Spiel' })).toBeInTheDocument();
            expect(screen.getByRole('heading', { name: 'Team 1' })).toBeInTheDocument();
            expect(screen.getByRole('heading', { name: 'Team 2' })).toBeInTheDocument();
            expect(screen.getAllByRole('button', { name: 'Spieler wählen' })).toHaveLength(4);
        });
        it('says the Circle was not found for an unknown address', async () => {
            circles.get.mockRejectedValue(
                new ApiError({ code: 'NOT_FOUND', status: 404, field: null, message: 'gone' }),
            );
            renderApp('/c/unbekannt/tichu/new');

            expect(await screen.findByRole('alert')).toHaveTextContent('Gruppe nicht gefunden');
            expect(screen.queryByRole('heading', { name: 'Neues Spiel' })).not.toBeInTheDocument();
        });

        it('shows the Circle password form in place of the New Game screen without access', async () => {
            circles.get.mockRejectedValue(
                new ApiError({ code: 'UNAUTHENTICATED', status: 401, field: null, message: 'no' }),
            );
            renderApp('/c/freitagsrunde/tichu/new');

            expect(
                await screen.findByRole('heading', { name: 'Gruppe öffnen' }),
            ).toBeInTheDocument();
            expect(screen.getByLabelText('Passwort')).toHaveAttribute('type', 'password');
            expect(screen.queryByRole('heading', { name: 'Neues Spiel' })).not.toBeInTheDocument();
        });
    });

    describe('Seat sheet', () => {
        const anna = { id: 'p-1', name: 'Anna Berg' };
        const bernd = { id: 'p-2', name: 'Bernd Koch' };
        const carla = { id: 'p-3', name: 'Carla Ruiz' };

        beforeEach(() => {
            circles.get.mockResolvedValue(shared);
            players.list.mockResolvedValue([anna, bernd, carla]);
        });

        it('lists the Circle Players in the order returned, filters them by search and seats the picked Player', async () => {
            renderApp('/c/freitagsrunde/tichu/new');

            await userEvent.click(
                (await screen.findAllByRole('button', { name: 'Spieler wählen' }))[0]!,
            );

            const dialog = await screen.findByRole('dialog');
            expect(
                within(dialog).getByRole('heading', { name: 'Team 1 · Platz 1' }),
            ).toBeInTheDocument();
            expect(
                within(dialog)
                    .getAllByRole('listitem')
                    .map((item) => item.textContent),
            ).toEqual(['Anna Berg', 'Bernd Koch', 'Carla Ruiz']);

            await userEvent.type(within(dialog).getByRole('searchbox', { name: 'Suchen' }), 'ERG');
            expect(
                within(dialog)
                    .getAllByRole('listitem')
                    .map((item) => item.textContent),
            ).toEqual(['Anna Berg']);

            await userEvent.click(within(dialog).getByRole('button', { name: 'Anna Berg' }));

            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
            expect(screen.getByRole('button', { name: 'Anna Berg' })).toBeInTheDocument();
        });

        it('leaves a seated Player out of the sheet of another seat', async () => {
            renderApp('/c/freitagsrunde/tichu/new');

            await userEvent.click(
                (await screen.findAllByRole('button', { name: 'Spieler wählen' }))[0]!,
            );
            await userEvent.click(
                within(await screen.findByRole('dialog')).getByRole('button', {
                    name: 'Anna Berg',
                }),
            );
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

            await userEvent.click(
                (await screen.findAllByRole('button', { name: 'Spieler wählen' }))[0]!,
            );
            const dialog = await screen.findByRole('dialog');

            expect(
                within(dialog).getByRole('heading', { name: 'Team 1 · Platz 2' }),
            ).toBeInTheDocument();
            expect(
                within(dialog).queryByRole('button', { name: 'Anna Berg' }),
            ).not.toBeInTheDocument();
            expect(within(dialog).getByRole('button', { name: 'Bernd Koch' })).toBeInTheDocument();
        });

        it('changes a filled seat to another Player and clears it from the sheet', async () => {
            renderApp('/c/freitagsrunde/tichu/new');

            await userEvent.click(
                (await screen.findAllByRole('button', { name: 'Spieler wählen' }))[0]!,
            );
            await userEvent.click(
                within(await screen.findByRole('dialog')).getByRole('button', {
                    name: 'Anna Berg',
                }),
            );
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

            await userEvent.click(screen.getByRole('button', { name: 'Anna Berg' }));
            let dialog = await screen.findByRole('dialog');
            await userEvent.click(within(dialog).getByRole('button', { name: 'Bernd Koch' }));
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
            expect(screen.getByRole('button', { name: 'Bernd Koch' })).toBeInTheDocument();
            expect(screen.queryByRole('button', { name: 'Anna Berg' })).not.toBeInTheDocument();

            await userEvent.click(screen.getByRole('button', { name: 'Bernd Koch' }));
            dialog = await screen.findByRole('dialog');
            await userEvent.click(within(dialog).getByRole('button', { name: 'Platz leeren' }));
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
            expect(screen.queryByRole('button', { name: 'Bernd Koch' })).not.toBeInTheDocument();
            expect(screen.getAllByRole('button', { name: 'Spieler wählen' })).toHaveLength(4);
        });
    });
    describe('New Player and Guest', () => {
        const anna = { id: 'p-1', name: 'Anna Berg' };
        const bernd = { id: 'p-2', name: 'Bernd Koch' };
        const carla = { id: 'p-3', name: 'Carla Ruiz' };

        beforeEach(() => {
            circles.get.mockResolvedValue(shared);
            players.list.mockResolvedValue([anna, bernd, carla]);
        });

        /** Opens the first empty seat; seats fill in order, so this is the next one to fill. */
        async function openFirstEmptySeat() {
            await userEvent.click(
                (await screen.findAllByRole('button', { name: 'Spieler wählen' }))[0]!,
            );
            return screen.findByRole('dialog');
        }

        async function typeName(dialog: HTMLElement, text: string) {
            await userEvent.type(within(dialog).getByRole('searchbox', { name: 'Suchen' }), text);
        }

        it('offers a New Player and a Guest for the typed name, shown normalized', async () => {
            renderApp('/c/freitagsrunde/tichu/new');
            const dialog = await openFirstEmptySeat();

            await typeName(dialog, '  tom   MÜLLER ');

            expect(
                within(dialog).getByRole('button', { name: 'Neuer Spieler „tom MÜLLER“' }),
            ).toBeInTheDocument();
            expect(
                within(dialog).getByRole('button', { name: 'Gast „tom MÜLLER“' }),
            ).toBeInTheDocument();
        });

        it('hides both offers when the typed name matches a Circle Player seated elsewhere', async () => {
            renderApp('/c/freitagsrunde/tichu/new');
            let dialog = await openFirstEmptySeat();
            await userEvent.click(within(dialog).getByRole('button', { name: 'Anna Berg' }));
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

            dialog = await openFirstEmptySeat();
            await typeName(dialog, 'Tom');
            expect(within(dialog).getByRole('button', { name: 'Gast „Tom“' })).toBeInTheDocument();
            await userEvent.clear(within(dialog).getByRole('searchbox', { name: 'Suchen' }));
            await typeName(dialog, 'anna   berg');

            expect(
                within(dialog).queryByRole('button', { name: /^Neuer Spieler/ }),
            ).not.toBeInTheDocument();
            expect(within(dialog).queryByRole('button', { name: /^Gast/ })).not.toBeInTheDocument();
        });

        it('hides both offers when another seat already holds a Guest of that name', async () => {
            renderApp('/c/freitagsrunde/tichu/new');
            let dialog = await openFirstEmptySeat();
            await typeName(dialog, 'Tom');
            await userEvent.click(within(dialog).getByRole('button', { name: 'Gast „Tom“' }));
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

            dialog = await openFirstEmptySeat();
            await typeName(dialog, 'TOM  ');

            expect(
                within(dialog).queryByRole('button', { name: /^Neuer Spieler/ }),
            ).not.toBeInTheDocument();
            expect(within(dialog).queryByRole('button', { name: /^Gast/ })).not.toBeInTheDocument();
        });

        it('adds a New Player through the Circle, seats them and closes the sheet', async () => {
            let resolveAdd: (player: { id: string; name: string }) => void = () => {};
            players.add.mockReturnValue(
                new Promise((resolve) => {
                    resolveAdd = resolve;
                }),
            );
            renderApp('/c/freitagsrunde/tichu/new');
            const dialog = await openFirstEmptySeat();
            await typeName(dialog, 'Dora');

            await userEvent.click(
                within(dialog).getByRole('button', { name: 'Neuer Spieler „Dora“' }),
            );
            expect(
                within(dialog).getByRole('button', { name: 'Neuer Spieler „Dora“' }),
            ).toBeDisabled();

            resolveAdd({ id: 'p-4', name: 'Dora' });

            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
            expect(players.add).toHaveBeenCalledWith('freitagsrunde', 'Dora');
            expect(screen.getByRole('button', { name: 'Dora' })).toBeInTheDocument();
        });

        it('lists a new Player in the other seats once their seat is cleared', async () => {
            players.add.mockResolvedValue({ id: 'p-4', name: 'Dora' });
            renderApp('/c/freitagsrunde/tichu/new');
            let dialog = await openFirstEmptySeat();
            await typeName(dialog, 'Dora');
            await userEvent.click(
                within(dialog).getByRole('button', { name: 'Neuer Spieler „Dora“' }),
            );
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

            await userEvent.click(screen.getByRole('button', { name: 'Dora' }));
            dialog = await screen.findByRole('dialog');
            await userEvent.click(within(dialog).getByRole('button', { name: 'Platz leeren' }));
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

            dialog = await openFirstEmptySeat();
            expect(within(dialog).getByRole('button', { name: 'Dora' })).toBeInTheDocument();
        });

        it('lists a new Player among the others in the order the backend sorts them', async () => {
            players.list.mockResolvedValue([
                { id: 'p-1', name: 'Anna' },
                { id: 'p-9', name: 'Zoe' },
            ]);
            players.add.mockResolvedValue({ id: 'p-4', name: 'Ärger' });
            renderApp('/c/freitagsrunde/tichu/new');
            let dialog = await openFirstEmptySeat();
            await typeName(dialog, 'Ärger');
            await userEvent.click(
                within(dialog).getByRole('button', { name: 'Neuer Spieler „Ärger“' }),
            );
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

            await userEvent.click(screen.getByRole('button', { name: 'Ärger' }));
            dialog = await screen.findByRole('dialog');
            await userEvent.click(within(dialog).getByRole('button', { name: 'Platz leeren' }));
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

            dialog = await openFirstEmptySeat();
            expect(
                within(dialog)
                    .getAllByRole('listitem')
                    .map((item) => item.textContent),
            ).toEqual(['Anna', 'Zoe', 'Ärger']);
        });

        it('keeps the sheet open with the name-taken hint and clears it when typing again', async () => {
            players.add.mockRejectedValue(
                new ApiError({
                    code: 'PLAYER_NAME_TAKEN',
                    status: 409,
                    field: 'name',
                    message: 'taken',
                }),
            );
            renderApp('/c/freitagsrunde/tichu/new');
            const dialog = await openFirstEmptySeat();
            await typeName(dialog, 'Tom');
            await userEvent.click(
                within(dialog).getByRole('button', { name: 'Neuer Spieler „Tom“' }),
            );

            expect(await within(dialog).findByRole('alert')).toHaveTextContent(
                'Dieser Name ist schon vergeben. Füge eine Initiale hinzu, z. B. „Tom K.“',
            );
            expect(screen.getByRole('dialog')).toBeInTheDocument();

            await typeName(dialog, 'x');
            expect(within(dialog).queryByRole('alert')).not.toBeInTheDocument();
        });

        it('shows any other failure of a New Player in the usual error text', async () => {
            players.add.mockRejectedValue(
                new ApiError({ code: 'FORBIDDEN', status: 403, field: null, message: 'no' }),
            );
            renderApp('/c/freitagsrunde/tichu/new');
            const dialog = await openFirstEmptySeat();
            await typeName(dialog, 'Tom');
            await userEvent.click(
                within(dialog).getByRole('button', { name: 'Neuer Spieler „Tom“' }),
            );

            expect(await within(dialog).findByRole('alert')).toHaveTextContent(
                'Du hast keine Berechtigung für diese Aktion.',
            );
        });

        it('seats a Guest with a Guest label and still offers to clear the seat', async () => {
            renderApp('/c/freitagsrunde/tichu/new');
            const dialog = await openFirstEmptySeat();
            await typeName(dialog, 'Tom');
            await userEvent.click(within(dialog).getByRole('button', { name: 'Gast „Tom“' }));
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

            const seat = screen.getByRole('button', { name: /^Tom/ });
            expect(within(seat).getByText('Gast')).toBeInTheDocument();

            await userEvent.click(seat);
            const seatSheet = await screen.findByRole('dialog');
            expect(
                within(seatSheet).getByRole('button', { name: 'Platz leeren' }),
            ).toBeInTheDocument();
        });
    });
});
