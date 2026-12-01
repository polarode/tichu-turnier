import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import { PlayersRepository } from '@/players-api/players.repository.ts';
import { PlaysRepository } from '@/plays-api/plays.repository.ts';
import { TichuMatchesRepository } from '@/tichu-matches-api/tichu-matches.repository.ts';
import { toast } from '@tichu/ui/sonner.tsx';
import type { TichuMatch } from '@/domain/tichu-match.domain.ts';
import {
    readTichuDraft,
    tichuMatchDraftKey,
    writeTichuSeats,
} from '@/features/games/tichu/tichu-draft.ts';
import { ApiError } from '@/shared/api/api-error.ts';
import { tichuMatchQueryKey } from '@/shared/constants/query-keys.ts';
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

const anna = { kind: 'player' as const, playerId: 'p-1', name: 'Anna Berg' };
const bernd = { kind: 'player' as const, playerId: 'p-2', name: 'Bernd Koch' };
const carla = { kind: 'player' as const, playerId: 'p-3', name: 'Carla Ruiz' };
const tom = { kind: 'guest' as const, name: 'Tom' };
const gerd = { kind: 'guest' as const, name: 'Gerd' };

const noSession = () =>
    new ApiError({ code: 'UNAUTHENTICATED', status: 401, field: null, message: 'no session' });

const shared = {
    id: 'c-1',
    slug: 'freitagsrunde',
    name: 'Freitagsrunde',
    access: 'SHARED_LOGIN' as const,
};

const MATCH_PATH = '/c/freitagsrunde/tichu/match/play-1';

/** The Match to 500 that is running, seated as the table started it: Anna, Tom, Bernd, Gerd. */
const runningMatch = (overrides: Partial<TichuMatch> = {}): TichuMatch => ({
    playId: 'play-1',
    target: 500,
    status: 'RUNNING',
    winningSide: null,
    totals: [0, 0],
    tie: false,
    startedAt: new Date(2026, 10, 30, 19, 0),
    lastActivityAt: new Date(2026, 10, 30, 19, 0),
    finishedAt: null,
    lineUp: [
        { seat: 0, participant: anna },
        { seat: 1, participant: tom },
        { seat: 2, participant: bernd },
        { seat: 3, participant: gerd },
    ],
    games: [],
    ...overrides,
});

/** Game 1 as the table scores it: Anna and Tom 150, Bernd and Gerd -50. */
const game1: TichuMatch['games'][number] = {
    number: 1,
    recordedAt: new Date(2026, 10, 30, 20, 0),
    beschiss: false,
    doubleWin: false,
    teams: [
        {
            baseScore: 50,
            score: 150,
            seats: [
                { participant: anna, position: 1, call: 'NONE', bombs: 0 },
                { participant: tom, position: 3, call: 'NONE', bombs: 0 },
            ],
        },
        {
            baseScore: 50,
            score: -50,
            seats: [
                { participant: bernd, position: 2, call: 'NONE', bombs: 0 },
                { participant: gerd, position: 4, call: 'NONE', bombs: 0 },
            ],
        },
    ],
};

/**
 * Game 2 with Carla in Tom's seat: Anna and Carla take the first two places (a double win,
 * 250), Bernd and Gerd -100 with one bomb from Bernd.
 */
const game2: TichuMatch['games'][number] = {
    number: 2,
    recordedAt: new Date(2026, 10, 30, 21, 0),
    beschiss: false,
    doubleWin: true,
    teams: [
        {
            baseScore: 100,
            score: 250,
            seats: [
                { participant: anna, position: 1, call: 'NONE', bombs: 0 },
                { participant: carla, position: 2, call: 'SMALL', bombs: 0 },
            ],
        },
        {
            baseScore: 0,
            score: -100,
            seats: [
                { participant: bernd, position: 3, call: 'NONE', bombs: 1 },
                { participant: gerd, position: 4, call: 'NONE', bombs: 0 },
            ],
        },
    ],
};

describe('mittag match progress flows', () => {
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

    describe('running Match', () => {
        beforeEach(() => {
            matches.get.mockResolvedValue(
                runningMatch({ games: [game1, game2], totals: [400, -150] }),
            );
        });

        it('shows the Target, both Sides totals and the Next Game link', async () => {
            renderApp(MATCH_PATH);

            expect(
                await screen.findByRole('heading', { name: 'Match bis 500' }),
            ).toBeInTheDocument();
            expect(screen.getByText('400')).toBeInTheDocument();
            expect(screen.getByText('−150')).toBeInTheDocument();
            expect(screen.getByRole('link', { name: 'Nächstes Spiel' })).toHaveAttribute(
                'href',
                `${MATCH_PATH}/game`,
            );
        });

        it('labels each Side with its current line-up and marks the leader', async () => {
            renderApp(MATCH_PATH);

            expect(await screen.findByText('Anna Berg & Carla Ruiz')).toBeInTheDocument();
            expect(screen.getByText('Bernd Koch & Gerd')).toBeInTheDocument();
            expect(screen.getByText('400')).toHaveClass('font-bold');
            expect(screen.getByText('−150')).toHaveClass('font-normal');
            expect(screen.getByText('Führt')).toBeInTheDocument();
        });

        it('shows a progress bar toward the Target for each Side', async () => {
            renderApp(MATCH_PATH);

            const leaders = await screen.findByRole('progressbar', {
                name: 'Anna Berg & Carla Ruiz',
            });
            expect(leaders).toHaveAttribute('aria-valuemin', '0');
            expect(leaders).toHaveAttribute('aria-valuemax', '100');
            expect(leaders).toHaveAttribute('aria-valuenow', '80');
            expect(screen.getByRole('progressbar', { name: 'Bernd Koch & Gerd' })).toHaveAttribute(
                'aria-valuenow',
                '0',
            );
        });

        it('lists the Games newest first as cards headed by their Game number, without the Tichu chip', async () => {
            renderApp(MATCH_PATH);

            const cards = await screen.findAllByRole('article');
            expect(cards).toHaveLength(2);
            expect(within(cards[0]!).getByText('Spiel 2')).toBeInTheDocument();
            expect(within(cards[0]!).getByText('21:00')).toBeInTheDocument();
            expect(within(cards[1]!).getByText('Spiel 1')).toBeInTheDocument();
            expect(within(cards[0]!).queryByText('Tichu', { selector: 'span' })).toBeNull();
            expect(within(cards[0]!).getByText('Doppelsieg')).toBeInTheDocument();
        });

        it('shows the four names of each Game with the call badges and bombs', async () => {
            renderApp(MATCH_PATH);

            const cards = await screen.findAllByRole('article');
            expect(within(cards[0]!).getByRole('img', { name: '1 Bombe' })).toBeInTheDocument();
            expect(within(cards[0]!).getByText('Carla Ruiz')).toBeInTheDocument();
        });
    });

    describe('Match actions', () => {
        beforeEach(() => {
            matches.get.mockResolvedValue(runningMatch({ games: [game1] }));
        });

        it('abandons the running Match from the menu after a confirmation and shows it as abandoned', async () => {
            const abandoned = runningMatch({
                games: [game1],
                status: 'ABANDONED',
                finishedAt: new Date(2026, 10, 30, 22, 0),
            });
            matches.abandon.mockResolvedValue(abandoned);
            renderApp(MATCH_PATH);
            await screen.findByRole('heading', { name: 'Match bis 500' });

            await userEvent.click(screen.getByRole('button', { name: 'Match-Aktionen' }));
            await userEvent.click(screen.getByRole('menuitem', { name: 'Match abbrechen' }));
            const dialog = await screen.findByRole('dialog');
            expect(
                within(dialog).getByText(
                    'Das Match endet ohne Sieger. Die Spiele bleiben gespeichert.',
                ),
            ).toBeInTheDocument();
            expect(matches.abandon).not.toHaveBeenCalled();
            // The Plays refetch after the change, so the Match answers its new status as the server would.
            matches.get.mockResolvedValue(abandoned);
            await userEvent.click(within(dialog).getByRole('button', { name: 'Match abbrechen' }));

            expect(await screen.findByText('Abgebrochen')).toBeInTheDocument();
            expect(matches.abandon).toHaveBeenCalledTimes(1);
            expect(matches.abandon).toHaveBeenCalledWith('freitagsrunde', 'play-1');
            expect(screen.queryByRole('link', { name: 'Nächstes Spiel' })).not.toBeInTheDocument();
        });

        it("clears the draft of the Match's next Game when the Match is abandoned", async () => {
            const key = tichuMatchDraftKey('freitagsrunde', 'play-1');
            writeTichuSeats(key, [{ kind: 'player', playerId: 'p-1' }, null, null, null]);
            const abandoned = runningMatch({
                games: [game1],
                status: 'ABANDONED',
                finishedAt: new Date(2026, 10, 30, 22, 0),
            });
            matches.abandon.mockResolvedValue(abandoned);
            renderApp(MATCH_PATH);
            await screen.findByRole('heading', { name: 'Match bis 500' });
            expect(readTichuDraft(key)).not.toBeNull();

            await userEvent.click(screen.getByRole('button', { name: 'Match-Aktionen' }));
            await userEvent.click(screen.getByRole('menuitem', { name: 'Match abbrechen' }));
            const dialog = await screen.findByRole('dialog');
            // The Plays refetch after the change, so the Match answers its new status as the server would.
            matches.get.mockResolvedValue(abandoned);
            await userEvent.click(within(dialog).getByRole('button', { name: 'Match abbrechen' }));

            expect(await screen.findByText('Abgebrochen')).toBeInTheDocument();
            expect(readTichuDraft(key)).toBeNull();
        });

        it("clears the draft of the Match's next Game when a tied Match is declared a draw", async () => {
            const key = tichuMatchDraftKey('freitagsrunde', 'play-1');
            writeTichuSeats(key, [{ kind: 'player', playerId: 'p-1' }, null, null, null]);
            matches.get.mockResolvedValue(
                runningMatch({ games: [game1], totals: [500, 500], tie: true }),
            );
            matches.draw.mockResolvedValue(
                runningMatch({
                    games: [game1],
                    totals: [500, 500],
                    status: 'DRAW',
                    tie: true,
                    finishedAt: new Date(2026, 10, 30, 22, 0),
                }),
            );
            renderApp(MATCH_PATH);
            const banner = await screen.findByRole('status');
            expect(readTichuDraft(key)).not.toBeNull();

            await userEvent.click(within(banner).getByRole('button', { name: 'Unentschieden' }));
            const dialog = await screen.findByRole('dialog');
            await userEvent.click(
                within(dialog).getByRole('button', { name: 'Unentschieden erklären' }),
            );

            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
            expect(readTichuDraft(key)).toBeNull();
        });

        it('discards a Match with no Game on abandon: the dialog says so, Home opens with the discarded toast and the draft is gone', async () => {
            const key = tichuMatchDraftKey('freitagsrunde', 'play-1');
            writeTichuSeats(key, [{ kind: 'player', playerId: 'p-1' }, null, null, null]);
            matches.get.mockResolvedValue(runningMatch());
            matches.abandon.mockResolvedValue(null);
            const { router, queryClient } = renderApp(MATCH_PATH);
            await screen.findByRole('heading', { name: 'Match bis 500' });

            await userEvent.click(screen.getByRole('button', { name: 'Match-Aktionen' }));
            await userEvent.click(screen.getByRole('menuitem', { name: 'Match abbrechen' }));
            const dialog = await screen.findByRole('dialog');
            expect(
                within(dialog).getByText(
                    'Es wurde nichts gespielt, deshalb wird das Match verworfen.',
                ),
            ).toBeInTheDocument();
            await userEvent.click(within(dialog).getByRole('button', { name: 'Match abbrechen' }));

            expect(await screen.findByText('Match verworfen')).toBeInTheDocument();
            await waitFor(() => expect(router.state.location.pathname).toBe('/c/freitagsrunde'));
            expect(matches.abandon).toHaveBeenCalledWith('freitagsrunde', 'play-1');
            expect(
                queryClient.getQueryData(tichuMatchQueryKey('freitagsrunde', 'play-1')),
            ).toBeUndefined();
            expect(readTichuDraft(key)).toBeNull();
        });

        it('keeps the Match running when the abandon confirmation is cancelled', async () => {
            renderApp(MATCH_PATH);
            await screen.findByRole('heading', { name: 'Match bis 500' });

            await userEvent.click(screen.getByRole('button', { name: 'Match-Aktionen' }));
            await userEvent.click(screen.getByRole('menuitem', { name: 'Match abbrechen' }));
            const dialog = await screen.findByRole('dialog');
            await userEvent.click(within(dialog).getByRole('button', { name: 'Abbrechen' }));

            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
            expect(matches.abandon).not.toHaveBeenCalled();
            expect(screen.getByText('Läuft')).toBeInTheDocument();
        });

        it('offers Declare a Draw in the menu only while the Match is tied', async () => {
            renderApp(MATCH_PATH);
            await screen.findByRole('heading', { name: 'Match bis 500' });

            await userEvent.click(screen.getByRole('button', { name: 'Match-Aktionen' }));
            expect(screen.getByRole('menuitem', { name: 'Match abbrechen' })).toBeInTheDocument();
            expect(
                screen.queryByRole('menuitem', { name: 'Unentschieden erklären' }),
            ).not.toBeInTheDocument();
        });

        it('offers Declare a Draw in the menu of a tied Match', async () => {
            matches.get.mockResolvedValue(
                runningMatch({ games: [game1], totals: [500, 500], tie: true }),
            );
            renderApp(MATCH_PATH);
            await screen.findByRole('status');

            await userEvent.click(screen.getByRole('button', { name: 'Match-Aktionen' }));

            expect(
                screen.getByRole('menuitem', { name: 'Unentschieden erklären' }),
            ).toBeInTheDocument();
        });
    });

    describe('tie', () => {
        const tied = runningMatch({ games: [game1], totals: [500, 500], tie: true });
        const drawn = runningMatch({
            games: [game1],
            totals: [500, 500],
            status: 'DRAW',
            tie: true,
            finishedAt: new Date(2026, 10, 30, 22, 0),
        });

        beforeEach(() => {
            matches.get.mockResolvedValue(tied);
            // The next Game's score step seats the Match's line-up, so the Players must be known.
            players.list.mockResolvedValue([
                { id: 'p-1', name: 'Anna Berg' },
                { id: 'p-2', name: 'Bernd Koch' },
                { id: 'p-3', name: 'Carla Ruiz' },
            ]);
        });

        it('shows the tie banner with a Draw that asks for confirmation and declares the draw', async () => {
            matches.draw.mockResolvedValue(drawn);
            renderApp(MATCH_PATH);

            const banner = await screen.findByRole('status');
            expect(
                within(banner).getByText(
                    'Gleichstand bei 500. Unentschieden erklären oder noch ein Spiel?',
                ),
            ).toBeInTheDocument();
            await userEvent.click(within(banner).getByRole('button', { name: 'Unentschieden' }));
            const dialog = await screen.findByRole('dialog');
            expect(matches.draw).not.toHaveBeenCalled();
            matches.get.mockResolvedValue(drawn);
            await userEvent.click(
                within(dialog).getByRole('button', { name: 'Unentschieden erklären' }),
            );

            await waitFor(() => expect(screen.queryByRole('status')).not.toBeInTheDocument());
            expect(screen.getByText('Unentschieden', { selector: 'span' })).toBeInTheDocument();
            expect(matches.draw).toHaveBeenCalledWith('freitagsrunde', 'play-1');
        });

        it('opens the choice dialog for ?tie=true and Another Game leads to the next Game', async () => {
            const { router } = renderApp(`${MATCH_PATH}?tie=true`);

            const dialog = await screen.findByRole('dialog');
            await userEvent.click(within(dialog).getByRole('link', { name: 'Noch ein Spiel' }));

            await waitFor(() => expect(router.state.location.pathname).toBe(`${MATCH_PATH}/game`));
            expect(await screen.findByRole('heading', { name: 'Spiel 2' })).toBeInTheDocument();
        });

        it('closes the choice dialog with Escape and removes tie from the search', async () => {
            const { router } = renderApp(`${MATCH_PATH}?tie=true`);
            await screen.findByRole('dialog');

            await userEvent.keyboard('{Escape}');

            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
            expect(router.state.location.search).toEqual({});
            expect(router.state.location.pathname).toBe(MATCH_PATH);
        });

        it('declares the draw straight from the choice dialog and removes tie from the search', async () => {
            matches.draw.mockResolvedValue(drawn);
            const { router } = renderApp(`${MATCH_PATH}?tie=true`);
            const dialog = await screen.findByRole('dialog');
            matches.get.mockResolvedValue(drawn);

            await userEvent.click(within(dialog).getByRole('button', { name: 'Unentschieden' }));

            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
            expect(matches.draw).toHaveBeenCalledTimes(1);
            expect(screen.getByText('Unentschieden', { selector: 'span' })).toBeInTheDocument();
            expect(router.state.location.search).toEqual({});
        });
    });

    describe('finished Match', () => {
        const won = runningMatch({
            status: 'WON',
            winningSide: 0,
            games: [game1],
            totals: [500, 120],
            finishedAt: new Date(2026, 10, 30, 22, 0),
        });

        it('shows who won the Match', async () => {
            matches.get.mockResolvedValue(won);
            renderApp(MATCH_PATH);

            expect(await screen.findByText('Anna Berg & Tom haben gewonnen')).toBeInTheDocument();
            expect(screen.getByText('Gewonnen')).toBeInTheDocument();
            expect(screen.queryByRole('link', { name: 'Nächstes Spiel' })).not.toBeInTheDocument();
        });

        it('offers Reopen Match to the Owner and reopens it after a confirmation', async () => {
            circles.get.mockResolvedValue({ ...shared, access: 'OWNER' });
            matches.get.mockResolvedValue(won);
            matches.reopen.mockResolvedValue(runningMatch({ games: [game1], totals: [500, 120] }));
            renderApp(MATCH_PATH);
            await screen.findByText('Gewonnen');

            await userEvent.click(screen.getByRole('button', { name: 'Match-Aktionen' }));
            await userEvent.click(screen.getByRole('menuitem', { name: 'Match wieder öffnen' }));
            const dialog = await screen.findByRole('dialog');
            matches.get.mockResolvedValue(runningMatch({ games: [game1], totals: [500, 120] }));
            await userEvent.click(
                within(dialog).getByRole('button', { name: 'Match wieder öffnen' }),
            );

            expect(await screen.findByText('Läuft', { selector: 'span' })).toBeInTheDocument();
            expect(matches.reopen).toHaveBeenCalledWith('freitagsrunde', 'play-1');
        });

        it('shows no menu on a finished Match to a Shared Login', async () => {
            matches.get.mockResolvedValue(won);
            renderApp(MATCH_PATH);
            await screen.findByText('Gewonnen');

            expect(
                screen.queryByRole('button', { name: 'Match-Aktionen' }),
            ).not.toBeInTheDocument();
        });
    });

    describe('unknown Match', () => {
        it('says the Match is not found and links back to the Circle', async () => {
            matches.get.mockRejectedValue(
                new ApiError({ code: 'NOT_FOUND', status: 404, field: null, message: 'x' }),
            );
            renderApp(MATCH_PATH);

            expect(await screen.findByText('Match nicht gefunden')).toBeInTheDocument();
            expect(screen.getByRole('link', { name: 'Zurück zur Gruppe' })).toHaveAttribute(
                'href',
                '/c/freitagsrunde',
            );
        });
    });

    describe('Match before its first Game', () => {
        it('says No Games yet while the Match has no Game', async () => {
            matches.get.mockResolvedValue(runningMatch());
            renderApp(MATCH_PATH);

            expect(await screen.findByText('Noch keine Spiele')).toBeInTheDocument();
        });
    });
});
