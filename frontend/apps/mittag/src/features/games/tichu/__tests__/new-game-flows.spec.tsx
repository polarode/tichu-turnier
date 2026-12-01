import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import { PlaysRepository } from '@/plays-api/plays.repository.ts';
import { PlayersRepository } from '@/players-api/players.repository.ts';
import { TichuGamesRepository } from '@/tichu-games-api/tichu-games.repository.ts';
import type { TichuGame } from '@/domain/tichu-game.domain.ts';
import type { LatestPlay } from '@/domain/play.domain.ts';
import { toast } from '@tichu/ui/sonner.tsx';
import { ApiError } from '@/shared/api/api-error.ts';
import { tichuDraftKey, writeTichuSeats } from '@/features/games/tichu/tichu-draft.ts';
import { renderApp } from '@/test-helpers/render-app.tsx';
import { latestPlayQueryKey } from '@/shared/constants/query-keys.ts';
import type { QueryClient } from '@tanstack/react-query';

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

vi.mock('@/plays-api/plays.repository.ts', () => ({
    PlaysRepository: {
        latest: vi.fn(),
        recent: vi.fn(),
        running: vi.fn(),
    },
}));

vi.mock('@/tichu-games-api/tichu-games.repository.ts', () => ({
    TichuGamesRepository: {
        record: vi.fn(),
    },
}));

const auth = vi.mocked(AuthRepository);
const circles = vi.mocked(CirclesRepository);
const players = vi.mocked(PlayersRepository);
const games = vi.mocked(TichuGamesRepository);
const plays = vi.mocked(PlaysRepository);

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
        window.localStorage.clear();
        vi.resetAllMocks();
        auth.session.mockRejectedValue(noSession());
        players.list.mockResolvedValue([]);
        plays.latest.mockResolvedValue(null);
        plays.recent.mockResolvedValue([]);
        plays.running.mockResolvedValue([]);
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

    describe('Tichu Game in two steps', () => {
        const anna = { id: 'p-1', name: 'Anna Berg' };
        const bernd = { id: 'p-2', name: 'Bernd Koch' };
        const carla = { id: 'p-3', name: 'Carla Ruiz' };

        /** The team names the score step's header shows for the line-up seated by the helpers below. */
        const HEADER = 'Anna Berg & Tom · Bernd Koch & Gerd';

        beforeEach(() => {
            // The toast store is module-level: a toast from an earlier test would show again.
            toast.dismiss();
            circles.get.mockResolvedValue(shared);
            players.list.mockResolvedValue([anna, bernd, carla]);
        });

        /** Seats a Circle Player in the first empty seat, which is the next one to fill. */
        async function seatPlayer(name: string) {
            await userEvent.click(
                (await screen.findAllByRole('button', { name: 'Spieler wählen' }))[0]!,
            );
            const dialog = await screen.findByRole('dialog');
            await userEvent.click(within(dialog).getByRole('button', { name }));
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
        }

        /** Seats a Guest in the first empty seat. */
        async function seatGuest(name: string) {
            await userEvent.click(
                (await screen.findAllByRole('button', { name: 'Spieler wählen' }))[0]!,
            );
            const dialog = await screen.findByRole('dialog');
            await userEvent.type(within(dialog).getByRole('searchbox', { name: 'Suchen' }), name);
            await userEvent.click(within(dialog).getByRole('button', { name: `Gast „${name}“` }));
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
        }

        /** Seats Anna Berg, Tom (Guest), Bernd Koch and Gerd (Guest) in seat order. */
        async function seatFullLineUp() {
            await seatPlayer('Anna Berg');
            await seatGuest('Tom');
            await seatPlayer('Bernd Koch');
            await seatGuest('Gerd');
        }

        /** The Game the Circle answers for the line-up below, scored by the server. */
        const savedGame: TichuGame = {
            playId: 'play-1',
            startedAt: new Date('2026-11-29T20:00:00+01:00'),
            beschiss: false,
            teams: [
                {
                    baseScore: 50,
                    score: 150,
                    seats: [
                        {
                            participant: { kind: 'player', playerId: 'p-1', name: 'Anna Berg' },
                            position: 1,
                            call: 'NONE',
                            bombs: 0,
                        },
                        {
                            participant: { kind: 'guest', name: 'Tom' },
                            position: 3,
                            call: 'NONE',
                            bombs: 0,
                        },
                    ],
                },
                {
                    baseScore: 50,
                    score: -50,
                    seats: [
                        {
                            participant: { kind: 'player', playerId: 'p-2', name: 'Bernd Koch' },
                            position: 2,
                            call: 'NONE',
                            bombs: 0,
                        },
                        {
                            participant: { kind: 'guest', name: 'Gerd' },
                            position: 4,
                            call: 'NONE',
                            bombs: 0,
                        },
                    ],
                },
            ],
        };

        /** Seats the full line-up, continues to the score step and finishes the four 1–4. */
        async function enterFullGame() {
            await seatFullLineUp();
            await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
            await screen.findByText(HEADER);
            for (const name of ['Anna Berg', 'Bernd Koch', 'Tom', 'Gerd']) {
                await userEvent.click(
                    screen.getByRole('button', {
                        name: `Nächste Platzierung setzen – ${name}`,
                    }),
                );
            }
        }

        it('keeps Continue disabled until all four seats are filled, then opens the score step with the team names', async () => {
            renderApp('/c/freitagsrunde/tichu/new');
            const cont = await screen.findByRole('button', { name: 'Weiter' });
            expect(cont).toBeDisabled();

            await seatPlayer('Anna Berg');
            await seatPlayer('Bernd Koch');
            await seatPlayer('Carla Ruiz');
            expect(cont).toBeDisabled();

            await seatGuest('Tom');
            expect(cont).toBeEnabled();

            await userEvent.click(cont);

            expect(
                await screen.findByText('Anna Berg & Bernd Koch · Carla Ruiz & Tom'),
            ).toBeInTheDocument();
            expect(screen.getByRole('button', { name: 'Spiel speichern' })).toBeInTheDocument();
        });

        it('goes Back to the line-up with the seats still seated', async () => {
            renderApp('/c/freitagsrunde/tichu/new');
            await seatFullLineUp();
            await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
            await screen.findByText(HEADER);

            await userEvent.click(screen.getByRole('link', { name: 'Zurück zur Aufstellung' }));

            expect(await screen.findByRole('button', { name: 'Anna Berg' })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: /^Tom/ })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: 'Bernd Koch' })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: /^Gerd/ })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: 'Weiter' })).toBeEnabled();
        });

        it('lands on the line-up when the score step is opened with no draft', async () => {
            const { router } = renderApp('/c/freitagsrunde/tichu/new/score');

            expect(await screen.findAllByRole('button', { name: 'Spieler wählen' })).toHaveLength(
                4,
            );
            await waitFor(() =>
                expect(router.state.location.pathname).toBe('/c/freitagsrunde/tichu/new'),
            );
        });

        it('lands on the line-up when the draft holds fewer than four seats', async () => {
            const first = renderApp('/c/freitagsrunde/tichu/new');
            await seatPlayer('Anna Berg');
            await seatPlayer('Bernd Koch');
            first.unmount();

            const { router } = renderApp('/c/freitagsrunde/tichu/new/score');

            await waitFor(() =>
                expect(router.state.location.pathname).toBe('/c/freitagsrunde/tichu/new'),
            );
            expect(await screen.findByRole('button', { name: 'Anna Berg' })).toBeInTheDocument();
            expect(screen.getAllByRole('button', { name: 'Spieler wählen' })).toHaveLength(2);
        });

        it('keeps the seats when the score step is reopened after a reload', async () => {
            const first = renderApp('/c/freitagsrunde/tichu/new');
            await seatFullLineUp();
            await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
            await screen.findByText(HEADER);
            first.unmount();

            const { router } = renderApp('/c/freitagsrunde/tichu/new/score');

            expect(await screen.findByText(HEADER)).toBeInTheDocument();
            expect(router.state.location.pathname).toBe('/c/freitagsrunde/tichu/new/score');
        });

        it('saves the seated line-up and the grid values, goes Home and shows the saved toast', async () => {
            games.record.mockResolvedValue(savedGame);
            const { router } = renderApp('/c/freitagsrunde/tichu/new');
            await enterFullGame();

            await userEvent.click(screen.getByRole('button', { name: 'Spiel speichern' }));

            expect(await screen.findByText('Spiel gespeichert')).toBeInTheDocument();
            expect(games.record).toHaveBeenCalledTimes(1);
            expect(games.record).toHaveBeenCalledWith('freitagsrunde', {
                beschiss: false,
                teams: [
                    {
                        baseScore: 50,
                        seats: [
                            {
                                participant: { kind: 'player', playerId: 'p-1', name: 'Anna Berg' },
                                position: 1,
                                call: 'NONE',
                                bombs: 0,
                            },
                            {
                                participant: { kind: 'guest', name: 'Tom' },
                                position: 3,
                                call: 'NONE',
                                bombs: 0,
                            },
                        ],
                    },
                    {
                        baseScore: 50,
                        seats: [
                            {
                                participant: {
                                    kind: 'player',
                                    playerId: 'p-2',
                                    name: 'Bernd Koch',
                                },
                                position: 2,
                                call: 'NONE',
                                bombs: 0,
                            },
                            {
                                participant: { kind: 'guest', name: 'Gerd' },
                                position: 4,
                                call: 'NONE',
                                bombs: 0,
                            },
                        ],
                    },
                ],
            });
            expect(router.state.location.pathname).toBe('/c/freitagsrunde');
            expect(await screen.findByRole('link', { name: 'Neues Spiel' })).toBeInTheDocument();
        });

        it('opens a New Game with empty seats after a save', async () => {
            games.record.mockResolvedValue(savedGame);
            renderApp('/c/freitagsrunde/tichu/new');
            await enterFullGame();
            await userEvent.click(screen.getByRole('button', { name: 'Spiel speichern' }));
            await screen.findByText('Spiel gespeichert');

            await userEvent.click(await screen.findByRole('link', { name: 'Neues Spiel' }));

            expect(await screen.findAllByRole('button', { name: 'Spieler wählen' })).toHaveLength(
                4,
            );
        });

        it('shows a refused line-up in the alert on the score step', async () => {
            games.record.mockRejectedValue(
                new ApiError({
                    code: 'INVALID_LINE_UP',
                    status: 400,
                    field: 'seats',
                    message: 'x',
                }),
            );
            renderApp('/c/freitagsrunde/tichu/new');
            await enterFullGame();

            await userEvent.click(screen.getByRole('button', { name: 'Spiel speichern' }));

            expect(await screen.findByRole('alert')).toHaveTextContent(
                'Diese Aufstellung geht nicht: Sitzt jemand doppelt oder heißt ein Gast wie ein Spieler?',
            );
            expect(screen.getByRole('button', { name: 'Spiel speichern' })).toBeInTheDocument();
        });

        it('shows a rejected finish position at the grid, not in the alert above Save', async () => {
            games.record.mockRejectedValue(
                new ApiError({
                    code: 'GAME_INVALID',
                    status: 400,
                    field: 'position',
                    message: 'x',
                }),
            );
            renderApp('/c/freitagsrunde/tichu/new');
            await enterFullGame();

            await userEvent.click(screen.getByRole('button', { name: 'Spiel speichern' }));

            const alert = await screen.findByRole('alert');
            expect(alert).toHaveTextContent('Diese Punkte verstoßen gegen eine Tichu-Regel.');
            // The grid's positions error sits above its base score slider; the alert above Save sits below it.
            expect(
                alert.compareDocumentPosition(screen.getByRole('slider')) &
                    Node.DOCUMENT_POSITION_FOLLOWING,
            ).toBeTruthy();
        });

        it('keeps the grid values of a half-filled Game through a reload', async () => {
            const first = renderApp('/c/freitagsrunde/tichu/new');
            await seatFullLineUp();
            await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
            await screen.findByText(HEADER);
            await userEvent.click(
                screen.getByRole('button', { name: 'Nächste Platzierung setzen – Anna Berg' }),
            );
            await userEvent.click(
                screen.getByRole('button', { name: 'Tichu-Ansage – Tom: keine' }),
            );
            first.unmount();

            renderApp('/c/freitagsrunde/tichu/new/score');

            expect(
                await screen.findByRole('button', {
                    name: 'Platzierung zurücksetzen – Anna Berg: 1.',
                }),
            ).toBeInTheDocument();
            expect(
                screen.getByRole('button', { name: 'Tichu-Ansage – Tom: Tichu' }),
            ).toBeInTheDocument();
        });

        it('keeps the grid values when Back and Continue return to the score step', async () => {
            renderApp('/c/freitagsrunde/tichu/new');
            await seatFullLineUp();
            await userEvent.click(screen.getByRole('button', { name: 'Weiter' }));
            await screen.findByText(HEADER);
            await userEvent.click(
                screen.getByRole('button', { name: 'Nächste Platzierung setzen – Anna Berg' }),
            );

            await userEvent.click(screen.getByRole('link', { name: 'Zurück zur Aufstellung' }));
            await userEvent.click(await screen.findByRole('button', { name: 'Weiter' }));
            await screen.findByText(HEADER);

            expect(
                screen.getByRole('button', {
                    name: 'Platzierung zurücksetzen – Anna Berg: 1.',
                }),
            ).toBeInTheDocument();
        });

        it('leaves the seat of a Player no longer in the Circle empty and keeps the other seats', async () => {
            window.localStorage.setItem(
                tichuDraftKey('freitagsrunde'),
                JSON.stringify({
                    seats: [
                        { kind: 'player', playerId: 'p-gone' },
                        { kind: 'player', playerId: 'p-2' },
                        { kind: 'guest', name: 'Tom' },
                        { kind: 'player', playerId: 'p-3' },
                    ],
                    values: {
                        positions: [null, null, null, null],
                        calls: ['NONE', 'NONE', 'NONE', 'NONE'],
                        bombs: [0, 0, 0, 0],
                        baseScoreTeam0: 50,
                        beschiss: false,
                    },
                }),
            );

            renderApp('/c/freitagsrunde/tichu/new');

            expect(await screen.findByRole('button', { name: 'Bernd Koch' })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: /^Tom/ })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: 'Carla Ruiz' })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: 'Spieler wählen' })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: 'Weiter' })).toBeDisabled();
        });
    });

    describe('Rematch', () => {
        const anna = { id: 'p-1', name: 'Anna Berg' };
        const bernd = { id: 'p-2', name: 'Bernd Koch' };
        const carla = { id: 'p-3', name: 'Carla Ruiz' };

        /** The fixed clock of the tests: the latest Play started 30 minutes before it. */
        const NOW = new Date('2026-11-30T20:00:00Z');

        /** The latest Tichu Play of the Circle: Anna, Tom (Guest), Bernd, Gerd (Guest) in seat order. */
        const latestPlay: LatestPlay = {
            playId: 'play-9',
            startedAt: new Date('2026-11-30T19:30:00Z'),
            lastActivityAt: new Date('2026-11-30T19:30:00Z'),
            participants: [
                { seat: 0, participant: { kind: 'player', playerId: 'p-1', name: 'Anna Berg' } },
                { seat: 1, participant: { kind: 'guest', name: 'Tom' } },
                { seat: 2, participant: { kind: 'player', playerId: 'p-2', name: 'Bernd Koch' } },
                { seat: 3, participant: { kind: 'guest', name: 'Gerd' } },
            ],
        };

        beforeEach(() => {
            vi.useFakeTimers({ toFake: ['Date'] });
            vi.setSystemTime(NOW);
            toast.dismiss();
            circles.get.mockResolvedValue(shared);
            players.list.mockResolvedValue([anna, bernd, carla]);
        });

        afterEach(() => {
            vi.useRealTimers();
        });

        /** Waits until the latest-Play query has answered, so a missing button is not just a slow one. */
        async function latestPlayAnswered(queryClient: QueryClient) {
            await waitFor(() =>
                expect(
                    queryClient.getQueryState(latestPlayQueryKey('freitagsrunde', 'TICHU'))?.status,
                ).toBe('success'),
            );
        }

        it('seats the latest Play line-up in one tap, and the button then disappears with Continue enabled', async () => {
            plays.latest.mockResolvedValue(latestPlay);
            renderApp('/c/freitagsrunde/tichu/new');

            await userEvent.click(await screen.findByRole('button', { name: 'Revanche' }));

            expect(plays.latest).toHaveBeenCalledWith('freitagsrunde', 'TICHU');
            expect(screen.getByRole('button', { name: 'Anna Berg' })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: /^Tom/ })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: 'Bernd Koch' })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: /^Gerd/ })).toBeInTheDocument();
            expect(
                screen.queryByRole('button', { name: 'Spieler wählen' }),
            ).not.toBeInTheDocument();
            expect(screen.queryByRole('button', { name: 'Revanche' })).not.toBeInTheDocument();
            expect(screen.getByRole('button', { name: 'Weiter' })).toBeEnabled();
        });

        it('offers no Rematch for a latest Play last active 2 hours 1 minute ago', async () => {
            plays.latest.mockResolvedValue({
                ...latestPlay,
                startedAt: new Date('2026-11-30T17:00:00Z'),
                lastActivityAt: new Date('2026-11-30T17:59:00Z'),
            });
            const { queryClient } = renderApp('/c/freitagsrunde/tichu/new');

            await screen.findAllByRole('button', { name: 'Spieler wählen' });
            await latestPlayAnswered(queryClient);
            expect(screen.queryByRole('button', { name: 'Revanche' })).not.toBeInTheDocument();
        });

        it('offers the Rematch of a Match last active 30 minutes ago, though the Match started 4 hours ago', async () => {
            plays.latest.mockResolvedValue({
                ...latestPlay,
                startedAt: new Date('2026-11-30T16:00:00Z'),
                lastActivityAt: new Date('2026-11-30T19:30:00Z'),
            });
            renderApp('/c/freitagsrunde/tichu/new');

            expect(await screen.findByRole('button', { name: 'Revanche' })).toBeInTheDocument();
        });

        it('offers no Rematch when the Circle has no Tichu Play yet', async () => {
            const { queryClient } = renderApp('/c/freitagsrunde/tichu/new');

            await screen.findAllByRole('button', { name: 'Spieler wählen' });
            await latestPlayAnswered(queryClient);
            expect(screen.queryByRole('button', { name: 'Revanche' })).not.toBeInTheDocument();
        });

        it('shows a restored draft as it is and overwrites it only on the tap', async () => {
            writeTichuSeats(tichuDraftKey('freitagsrunde'), [
                { kind: 'player', playerId: 'p-3' },
                null,
                null,
                null,
            ]);
            plays.latest.mockResolvedValue(latestPlay);
            const { queryClient } = renderApp('/c/freitagsrunde/tichu/new');

            expect(await screen.findByRole('button', { name: 'Carla Ruiz' })).toBeInTheDocument();
            await latestPlayAnswered(queryClient);
            expect(screen.getByRole('button', { name: 'Revanche' })).toBeInTheDocument();
            expect(screen.queryByRole('button', { name: 'Anna Berg' })).not.toBeInTheDocument();

            await userEvent.click(screen.getByRole('button', { name: 'Revanche' }));

            expect(screen.getByRole('button', { name: 'Anna Berg' })).toBeInTheDocument();
            expect(screen.queryByRole('button', { name: 'Carla Ruiz' })).not.toBeInTheDocument();
        });

        it('offers no Rematch when the seats already hold the latest Play line-up', async () => {
            writeTichuSeats(tichuDraftKey('freitagsrunde'), [
                { kind: 'player', playerId: 'p-1' },
                { kind: 'guest', name: 'Tom' },
                { kind: 'player', playerId: 'p-2' },
                { kind: 'guest', name: 'Gerd' },
            ]);
            plays.latest.mockResolvedValue(latestPlay);
            const { queryClient } = renderApp('/c/freitagsrunde/tichu/new');

            expect(await screen.findByRole('button', { name: 'Anna Berg' })).toBeInTheDocument();
            await latestPlayAnswered(queryClient);
            expect(screen.queryByRole('button', { name: 'Revanche' })).not.toBeInTheDocument();
        });

        it('leaves the seat of a Player no longer in the Circle empty, so Continue stays disabled', async () => {
            plays.latest.mockResolvedValue({
                ...latestPlay,
                participants: [
                    latestPlay.participants[0]!,
                    latestPlay.participants[1]!,
                    {
                        seat: 2,
                        participant: { kind: 'player', playerId: 'p-9', name: 'Dora Alt' },
                    },
                    latestPlay.participants[3]!,
                ],
            });
            renderApp('/c/freitagsrunde/tichu/new');

            await userEvent.click(await screen.findByRole('button', { name: 'Revanche' }));

            expect(screen.getByRole('button', { name: 'Anna Berg' })).toBeInTheDocument();
            expect(screen.getAllByRole('button', { name: 'Spieler wählen' })).toHaveLength(1);
            expect(screen.getByRole('button', { name: 'Weiter' })).toBeDisabled();
        });

        it('keeps the Rematch seats after a reload', async () => {
            plays.latest.mockResolvedValue(latestPlay);
            const first = renderApp('/c/freitagsrunde/tichu/new');
            await userEvent.click(await screen.findByRole('button', { name: 'Revanche' }));
            first.unmount();

            renderApp('/c/freitagsrunde/tichu/new');

            expect(await screen.findByRole('button', { name: 'Anna Berg' })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: /^Tom/ })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: 'Bernd Koch' })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: /^Gerd/ })).toBeInTheDocument();
            expect(screen.getByRole('button', { name: 'Weiter' })).toBeEnabled();
        });
    });
});
