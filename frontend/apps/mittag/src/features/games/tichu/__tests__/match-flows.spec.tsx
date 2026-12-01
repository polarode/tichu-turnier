import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import { PlaysRepository } from '@/plays-api/plays.repository.ts';
import { PlayersRepository } from '@/players-api/players.repository.ts';
import { TichuMatchesRepository } from '@/tichu-matches-api/tichu-matches.repository.ts';
import { toast } from '@tichu/ui/sonner.tsx';
import type { TichuMatch } from '@/domain/tichu-match.domain.ts';
import { readTichuDraft, tichuMatchDraftKey } from '@/features/games/tichu/tichu-draft.ts';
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

vi.mock('@/plays-api/plays.repository.ts', () => ({
    PlaysRepository: {
        latest: vi.fn(),
        recent: vi.fn(),
        running: vi.fn(),
    },
}));

vi.mock('@/tichu-matches-api/tichu-matches.repository.ts', () => ({
    TichuMatchesRepository: {
        create: vi.fn(),
        get: vi.fn(),
        recordGame: vi.fn(),
        abandon: vi.fn(),
        draw: vi.fn(),
        reopen: vi.fn(),
    },
}));

const auth = vi.mocked(AuthRepository);
const circles = vi.mocked(CirclesRepository);
const players = vi.mocked(PlayersRepository);
const plays = vi.mocked(PlaysRepository);
const matches = vi.mocked(TichuMatchesRepository);

/** Anna and Bernd as Match seats: a Circle Player by id, as the progress answers them. */
const annaSeat = { kind: 'player' as const, playerId: 'p-1', name: 'Anna Berg' };
const berndSeat = { kind: 'player' as const, playerId: 'p-2', name: 'Bernd Koch' };

const noSession = () =>
    new ApiError({ code: 'UNAUTHENTICATED', status: 401, field: null, message: 'no session' });

const shared = {
    id: 'c-1',
    slug: 'freitagsrunde',
    name: 'Freitagsrunde',
    access: 'SHARED_LOGIN' as const,
};

describe('mittag match flows', () => {
    beforeEach(() => {
        window.localStorage.clear();
        vi.resetAllMocks();
        auth.session.mockRejectedValue(noSession());
        players.list.mockResolvedValue([]);
        plays.latest.mockResolvedValue(null);
        plays.recent.mockResolvedValue([]);
        plays.running.mockResolvedValue([]);
        // The toast store is module-level: a toast from an earlier test would show again.
        toast.dismiss();
        circles.get.mockResolvedValue(shared);
    });

    describe('Circle home and New Match screen', () => {
        it('opens the New Match screen from a link on the Circle home', async () => {
            renderApp('/c/freitagsrunde');

            const link = await screen.findByRole('link', { name: 'Neues Match' });
            expect(link).toHaveAttribute('href', '/c/freitagsrunde/tichu/match/new');

            await userEvent.click(link);

            expect(await screen.findByRole('heading', { name: 'Neues Match' })).toBeInTheDocument();
        });
    });
    describe('New Match and its line-up', () => {
        const anna = { id: 'p-1', name: 'Anna Berg' };
        const bernd = { id: 'p-2', name: 'Bernd Koch' };
        const carla = { id: 'p-3', name: 'Carla Ruiz' };

        beforeEach(() => {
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

        /** The Match the Circle starts for the line-up above, to the target it is given. */
        const startedMatch = (target: number): TichuMatch => ({
            playId: 'play-1',
            target,
            status: 'RUNNING',
            winningSide: null,
            totals: [0, 0],
            tie: false,
            startedAt: new Date('2026-11-30T19:00:00Z'),
            lastActivityAt: new Date('2026-11-30T19:00:00Z'),
            finishedAt: null,
            lineUp: [
                { seat: 0, participant: annaSeat },
                { seat: 1, participant: { kind: 'guest', name: 'Tom' } },
                { seat: 2, participant: berndSeat },
                { seat: 3, participant: { kind: 'guest', name: 'Gerd' } },
            ],
            games: [],
        });

        it('starts a Match to a custom 750 with the seated line-up and lands on Game 1', async () => {
            matches.create.mockResolvedValue(startedMatch(750));
            matches.get.mockResolvedValue(startedMatch(750));
            const { router } = renderApp('/c/freitagsrunde/tichu/match/new');
            await seatFullLineUp();

            await userEvent.click(screen.getByRole('button', { name: 'Eigenes Ziel' }));
            await userEvent.type(screen.getByRole('spinbutton', { name: 'Zielpunkte' }), '750');
            await userEvent.click(screen.getByRole('button', { name: 'Match starten' }));

            await waitFor(() =>
                expect(router.state.location.pathname).toBe(
                    '/c/freitagsrunde/tichu/match/play-1/game',
                ),
            );
            expect(matches.create).toHaveBeenCalledWith('freitagsrunde', {
                target: 750,
                seats: [
                    { kind: 'player', playerId: 'p-1', name: 'Anna Berg' },
                    { kind: 'guest', name: 'Tom' },
                    { kind: 'player', playerId: 'p-2', name: 'Bernd Koch' },
                    { kind: 'guest', name: 'Gerd' },
                ],
            });
            expect(await screen.findByRole('heading', { name: 'Spiel 1' })).toBeInTheDocument();
            expect(screen.getByText('Anna Berg & Tom · Bernd Koch & Gerd')).toBeInTheDocument();
        });

        it('starts a Match to the preselected Target of 500 when the Target is not changed', async () => {
            matches.create.mockResolvedValue(startedMatch(500));
            matches.get.mockResolvedValue(startedMatch(500));
            renderApp('/c/freitagsrunde/tichu/match/new');
            await seatFullLineUp();

            await userEvent.click(screen.getByRole('button', { name: 'Match starten' }));

            await waitFor(() => expect(matches.create).toHaveBeenCalledTimes(1));
            expect(matches.create.mock.calls[0]?.[1].target).toBe(500);
        });

        it('shows a refused Match start above the line-up', async () => {
            matches.create.mockRejectedValue(
                new ApiError({
                    code: 'INVALID_LINE_UP',
                    status: 400,
                    field: 'seats',
                    message: 'x',
                }),
            );
            renderApp('/c/freitagsrunde/tichu/match/new');
            await seatFullLineUp();

            await userEvent.click(screen.getByRole('button', { name: 'Match starten' }));

            expect(await screen.findByRole('alert')).toHaveTextContent(
                'Diese Aufstellung geht nicht: Sitzt jemand doppelt oder heißt ein Gast wie ein Spieler?',
            );
            expect(screen.getByRole('button', { name: 'Match starten' })).toBeEnabled();
        });

        it('keeps Start Match disabled while the custom Target is no multiple of 50', async () => {
            renderApp('/c/freitagsrunde/tichu/match/new');
            await seatFullLineUp();

            await userEvent.click(screen.getByRole('button', { name: 'Eigenes Ziel' }));
            await userEvent.type(screen.getByRole('spinbutton', { name: 'Zielpunkte' }), '755');

            expect(
                screen.getByText('Ziel: ein Vielfaches von 50 zwischen 100 und 10000'),
            ).toBeInTheDocument();
            expect(screen.getByRole('button', { name: 'Match starten' })).toBeDisabled();
            expect(matches.create).not.toHaveBeenCalled();
        });
    });
    describe('Game of a Match', () => {
        const anna = { id: 'p-1', name: 'Anna Berg' };
        const bernd = { id: 'p-2', name: 'Bernd Koch' };
        const carla = { id: 'p-3', name: 'Carla Ruiz' };
        const tom = { kind: 'guest' as const, name: 'Tom' };
        const gerd = { kind: 'guest' as const, name: 'Gerd' };

        beforeEach(() => {
            players.list.mockResolvedValue([anna, bernd, carla]);
        });

        /** The Match to 500 that is running with Game 1 as its next Game, seated as the table started it. */
        const runningMatch = (overrides: Partial<TichuMatch> = {}): TichuMatch => ({
            playId: 'play-1',
            target: 500,
            status: 'RUNNING',
            winningSide: null,
            totals: [0, 0],
            tie: false,
            startedAt: new Date('2026-11-30T19:00:00Z'),
            lastActivityAt: new Date('2026-11-30T19:00:00Z'),
            finishedAt: null,
            lineUp: [
                { seat: 0, participant: annaSeat },
                { seat: 1, participant: tom },
                { seat: 2, participant: berndSeat },
                { seat: 3, participant: gerd },
            ],
            games: [],
            ...overrides,
        });

        /** Game 1 as the table scores it: Anna and Tom 150, Bernd and Gerd -50. */
        const game1 = {
            number: 1,
            recordedAt: new Date('2026-11-30T20:00:00Z'),
            beschiss: false,
            doubleWin: false,
            teams: [
                {
                    baseScore: 50,
                    score: 150,
                    seats: [
                        { participant: annaSeat, position: 1, call: 'NONE' as const, bombs: 0 },
                        { participant: tom, position: 3, call: 'NONE' as const, bombs: 0 },
                    ],
                },
                {
                    baseScore: 50,
                    score: -50,
                    seats: [
                        { participant: berndSeat, position: 2, call: 'NONE' as const, bombs: 0 },
                        { participant: gerd, position: 4, call: 'NONE' as const, bombs: 0 },
                    ],
                },
            ],
        } satisfies TichuMatch['games'][number];

        /** Picks the finish positions 1–4 of the grid in the order the table finished. */
        async function finishGame1(order = ['Anna Berg', 'Bernd Koch', 'Tom', 'Gerd']) {
            for (const name of order) {
                await userEvent.click(
                    screen.getByRole('button', {
                        name: `Nächste Platzierung setzen – ${name}`,
                    }),
                );
            }
        }

        it('leaves a Match that is no longer running for its progress screen', async () => {
            matches.get.mockResolvedValue(runningMatch({ status: 'WON', winningSide: 0 }));
            const { router } = renderApp('/c/freitagsrunde/tichu/match/play-1/game');

            await waitFor(() =>
                expect(router.state.location.pathname).toBe('/c/freitagsrunde/tichu/match/play-1'),
            );
            expect(
                screen.queryByRole('button', { name: 'Spiel speichern' }),
            ).not.toBeInTheDocument();
        });

        it('answers a tie at the Target with tie=true on the progress screen', async () => {
            matches.get.mockResolvedValue(runningMatch());
            matches.recordGame.mockResolvedValue(
                runningMatch({ games: [game1], totals: [500, 500], tie: true }),
            );
            const { router } = renderApp('/c/freitagsrunde/tichu/match/play-1/game');
            expect(await screen.findByRole('heading', { name: 'Spiel 1' })).toBeInTheDocument();
            await finishGame1();

            await userEvent.click(screen.getByRole('button', { name: 'Spiel speichern' }));

            await waitFor(() =>
                expect(router.state.location.pathname).toBe('/c/freitagsrunde/tichu/match/play-1'),
            );
            expect(router.state.location.search).toEqual({ tie: true });
        });

        it('lets a substitute take a seat in the line-up and sends the substitute in the next save', async () => {
            matches.get.mockResolvedValue(runningMatch());
            matches.recordGame.mockResolvedValue(runningMatch({ games: [game1] }));
            const { router } = renderApp('/c/freitagsrunde/tichu/match/play-1/game');
            expect(await screen.findByRole('heading', { name: 'Spiel 1' })).toBeInTheDocument();

            await userEvent.click(screen.getByRole('link', { name: 'Aufstellung ändern' }));
            expect(await screen.findByRole('button', { name: 'Anna Berg' })).toBeInTheDocument();
            await userEvent.click(screen.getByRole('button', { name: 'Anna Berg' }));
            const dialog = await screen.findByRole('dialog');
            await userEvent.click(within(dialog).getByRole('button', { name: 'Carla Ruiz' }));
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
            await userEvent.click(screen.getByRole('button', { name: 'Fertig' }));

            await waitFor(() =>
                expect(router.state.location.pathname).toBe(
                    '/c/freitagsrunde/tichu/match/play-1/game',
                ),
            );
            expect(
                await screen.findByText('Carla Ruiz & Tom · Bernd Koch & Gerd'),
            ).toBeInTheDocument();
            await finishGame1(['Carla Ruiz', 'Bernd Koch', 'Tom', 'Gerd']);
            await userEvent.click(screen.getByRole('button', { name: 'Spiel speichern' }));

            await waitFor(() => expect(matches.recordGame).toHaveBeenCalledTimes(1));
            expect(matches.recordGame.mock.calls[0]?.[2].teams[0]?.seats[0]?.participant).toEqual({
                kind: 'player',
                playerId: 'p-3',
                name: 'Carla Ruiz',
            });
        });

        it('goes back to the Game from the line-up screen with its Back to Game link', async () => {
            matches.get.mockResolvedValue(runningMatch());
            const { router } = renderApp('/c/freitagsrunde/tichu/match/play-1/game');
            expect(await screen.findByRole('heading', { name: 'Spiel 1' })).toBeInTheDocument();
            await userEvent.click(screen.getByRole('link', { name: 'Aufstellung ändern' }));
            expect(
                await screen.findByRole('heading', { name: 'Aufstellung ändern' }),
            ).toBeInTheDocument();

            await userEvent.click(screen.getByRole('link', { name: 'Zurück zum Spiel' }));

            await waitFor(() =>
                expect(router.state.location.pathname).toBe(
                    '/c/freitagsrunde/tichu/match/play-1/game',
                ),
            );
            expect(await screen.findByRole('heading', { name: 'Spiel 1' })).toBeInTheDocument();
        });

        it('keeps the grid values of the next Game through a reload', async () => {
            matches.get.mockResolvedValue(runningMatch());
            const first = renderApp('/c/freitagsrunde/tichu/match/play-1/game');
            expect(await screen.findByRole('heading', { name: 'Spiel 1' })).toBeInTheDocument();
            await userEvent.click(
                screen.getByRole('button', { name: 'Nächste Platzierung setzen – Anna Berg' }),
            );
            first.unmount();

            renderApp('/c/freitagsrunde/tichu/match/play-1/game');

            expect(
                await screen.findByRole('button', {
                    name: 'Platzierung zurücksetzen – Anna Berg: 1.',
                }),
            ).toBeInTheDocument();
        });

        it('saves Game 1 of the Match, clears its draft and lands on the progress screen', async () => {
            matches.get.mockResolvedValue(runningMatch());
            matches.recordGame.mockResolvedValue(
                runningMatch({ games: [game1], totals: [150, -50] }),
            );
            const { router } = renderApp('/c/freitagsrunde/tichu/match/play-1/game');
            expect(await screen.findByRole('heading', { name: 'Spiel 1' })).toBeInTheDocument();
            await finishGame1();

            await userEvent.click(screen.getByRole('button', { name: 'Spiel speichern' }));

            await waitFor(() =>
                expect(router.state.location.pathname).toBe('/c/freitagsrunde/tichu/match/play-1'),
            );
            expect(matches.recordGame).toHaveBeenCalledTimes(1);
            expect(matches.recordGame).toHaveBeenCalledWith(
                'freitagsrunde',
                'play-1',
                expect.objectContaining({
                    teams: [
                        expect.objectContaining({
                            baseScore: 50,
                            seats: [
                                expect.objectContaining({
                                    participant: annaSeat,
                                    position: 1,
                                }),
                                expect.objectContaining({
                                    participant: tom,
                                    position: 3,
                                }),
                            ],
                        }),
                        expect.objectContaining({
                            baseScore: 50,
                            seats: [
                                expect.objectContaining({
                                    participant: berndSeat,
                                    position: 2,
                                }),
                                expect.objectContaining({
                                    participant: gerd,
                                    position: 4,
                                }),
                            ],
                        }),
                    ],
                }),
            );
            expect(readTichuDraft(tichuMatchDraftKey('freitagsrunde', 'play-1'))).toBeNull();
            expect(await screen.findByText('Spiel gespeichert')).toBeInTheDocument();
        });
    });
});
