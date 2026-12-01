import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import type { RecentPlay } from '@/domain/play.domain.ts';
import { PlaysRepository } from '@/plays-api/plays.repository.ts';
import { ApiError, UNKNOWN_ERROR_CODE } from '@/shared/api/api-error.ts';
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

vi.mock('@/plays-api/plays.repository.ts', () => ({
    PlaysRepository: {
        latest: vi.fn(),
        recent: vi.fn(),
    },
}));

const auth = vi.mocked(AuthRepository);
const circles = vi.mocked(CirclesRepository);
const plays = vi.mocked(PlaysRepository);

const noSession = () =>
    new ApiError({ code: 'UNAUTHENTICATED', status: 401, field: null, message: 'no session' });

const shared = {
    id: 'c-1',
    slug: 'freitagsrunde',
    name: 'Freitagsrunde',
    access: 'SHARED_LOGIN' as const,
};

/** The fixed clock: Monday 30 November 2026, noon, local time. */
const NOW = new Date(2026, 10, 30, 12, 0);

/** Seats 0 and 2 are Players, seats 1 and 3 Guests, so both kinds show on every Tichu card. */
function seated(names: [string, string, string, string]): RecentPlay['participants'] {
    return names.map((name, seat) => ({
        seat,
        participant:
            seat % 2 === 1
                ? { kind: 'guest' as const, name }
                : { kind: 'player' as const, playerId: `p-${seat}`, name },
    }));
}

/** The seat details the backend sends with a Tichu Play: the finish position, call and bombs per seat. */
const SEATS_PLAY_1 = [
    { seat: 0, position: 1, call: 'SMALL', bombs: 0 },
    { seat: 1, position: 4, call: 'NONE', bombs: 1 },
    { seat: 2, position: 2, call: 'GRAND', bombs: 0 },
    { seat: 3, position: 3, call: 'NONE', bombs: 0 },
];

/** A double win: Team 1 finishes first and second, so the losing seats have no position. */
const SEATS_DOUBLE_WIN = [
    { seat: 0, position: 1, call: 'NONE', bombs: 0 },
    { seat: 1, position: 2, call: 'NONE', bombs: 0 },
    { seat: 2, position: null, call: 'SMALL', bombs: 0 },
    { seat: 3, position: null, call: 'NONE', bombs: 0 },
];

const RECENT: RecentPlay[] = [
    {
        playId: 'play-5',
        gameType: 'TICHU',
        startedAt: new Date(2026, 10, 30, 10, 0),
        participants: seated(['Mira', 'Tim', 'Uwe', 'Vera']),
        details: {
            beschiss: false,
            doubleWin: true,
            teams: [
                { baseScore: 100, score: 250 },
                { baseScore: 0, score: -100 },
            ],
            seats: SEATS_DOUBLE_WIN,
        },
    },
    {
        playId: 'play-1',
        gameType: 'TICHU',
        startedAt: new Date(2026, 10, 30, 9, 15),
        participants: seated(['Anna', 'Ben', 'Carl', 'Dora']),
        details: {
            beschiss: false,
            doubleWin: false,
            teams: [
                { baseScore: 50, score: 150 },
                { baseScore: 40, score: -50 },
            ],
            seats: SEATS_PLAY_1,
        },
    },
    {
        playId: 'play-2',
        gameType: 'MAHJONG',
        startedAt: new Date(2026, 10, 30, 8, 0),
        // Listed out of seat order on purpose: the card reads them by seat.
        participants: [
            { seat: 1, participant: { kind: 'guest', name: 'Jule' } },
            { seat: 0, participant: { kind: 'player', playerId: 'p-9', name: 'Ivo' } },
        ],
        details: { rounds: 3 },
    },
    {
        playId: 'play-3',
        gameType: 'TICHU',
        startedAt: new Date(2026, 10, 29, 22, 5),
        participants: seated(['Eva', 'Finn', 'Gil', 'Hanna']),
        details: {
            beschiss: true,
            doubleWin: false,
            teams: [
                { baseScore: 50, score: 100 },
                { baseScore: 50, score: 100 },
            ],
        },
    },
    {
        playId: 'play-4',
        gameType: 'TICHU',
        startedAt: new Date(2026, 10, 29, 20, 0),
        participants: seated(['Kai', 'Lea', 'Mo', 'Nia']),
        details: { beschiss: 'nein' },
    },
];

/** A Tichu Play recorded before the seat details existed: scores only. */
const OLD_SHAPE: RecentPlay = {
    playId: 'play-old',
    gameType: 'TICHU',
    startedAt: new Date(2026, 10, 30, 7, 0),
    participants: seated(['Mira', 'Tim', 'Uwe', 'Vera']),
    details: {
        teams: [
            { baseScore: 50, score: 60 },
            { baseScore: 40, score: 40 },
        ],
    },
};

describe('Circle home recent Plays', () => {
    beforeEach(() => {
        window.localStorage.clear();
        vi.resetAllMocks();
        vi.useFakeTimers({ toFake: ['Date'] });
        vi.setSystemTime(NOW);
        auth.session.mockRejectedValue(noSession());
        circles.get.mockResolvedValue(shared);
        plays.latest.mockResolvedValue(null);
    });

    afterEach(() => {
        vi.useRealTimers();
    });

    it('groups the recent Plays under Heute and Gestern and shows the time of each', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByRole('heading', { level: 3, name: 'Heute' })).toBeInTheDocument();
        expect(screen.getByRole('heading', { level: 3, name: 'Gestern' })).toBeInTheDocument();
        expect(screen.getByText('09:15')).toBeInTheDocument();
        expect(screen.getByText('22:05')).toBeInTheDocument();
    });

    it('shows both teams with their scores, the winner as won and the loser as lost', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByText('150')).toHaveAttribute('data-outcome', 'won');
        expect(screen.getByText('−50')).toHaveAttribute('data-outcome', 'lost');
        expect(screen.getByText('150')).toHaveClass('font-bold');
        expect(screen.getByText('−50')).toHaveClass('font-normal');
        expect(screen.getByText('Anna')).toBeInTheDocument();
        expect(screen.getByText('Carl')).toBeInTheDocument();
    });

    it('shows the Tichu name as a chip in the header of a Tichu card, after the time', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        const card = (await screen.findByText('150')).closest('article')!;
        expect(within(card).getByText('09:15')).toBeInTheDocument();
        expect(within(card).getByText('Tichu', { selector: 'span' })).toBeInTheDocument();
    });

    it('puts the time first and the Game Type chip last in the header, after the status chips', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        const card = (await screen.findByText('250')).closest('article')!;
        const time = within(card).getByText('10:00');
        const doubleWin = within(card).getByText('Doppelsieg');
        const gameChip = within(card).getByText('Tichu', { selector: 'span' });
        const follows = Node.DOCUMENT_POSITION_FOLLOWING;
        expect(time.compareDocumentPosition(doubleWin) & follows).toBeTruthy();
        expect(doubleWin.compareDocumentPosition(gameChip) & follows).toBeTruthy();
    });

    it('marks a Guest name in italics and a Player name upright', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByText('Ben')).toBeInTheDocument();
        expect(screen.getByText('Ben').tagName).toBe('EM');
        expect(screen.getByText('Anna').tagName).toBe('SPAN');
    });

    it('marks a tie as neither won nor lost', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        const scores = await screen.findAllByText('100');
        expect(scores).toHaveLength(2);
        for (const score of scores) expect(score).toHaveAttribute('data-outcome', 'tie');
    });

    it('shows each call with a T or GT badge, ✓ when it finished first and ✗ when it did not', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        expect(
            await screen.findByRole('img', { name: 'Tichu angesagt, geschafft' }),
        ).toHaveTextContent('T✓');
        expect(
            screen.getByRole('img', { name: 'Grand Tichu angesagt, nicht geschafft' }),
        ).toHaveTextContent('GT✗');
    });

    it('shows the bombs of a seat as a count', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByRole('img', { name: '1 Bombe' })).toBeInTheDocument();
    });

    it('shows the Doppelsieg chip only for a double win and the Beschiss chip only when true', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByText('Doppelsieg')).toBeInTheDocument();
        expect(screen.getAllByText('Doppelsieg')).toHaveLength(1);
        expect(screen.getByText('Beschiss')).toBeInTheDocument();
        expect(screen.getAllByText('Beschiss')).toHaveLength(1);
    });

    it('shows an old-shape Tichu Play with its scores and without badges, bombs or chips', async () => {
        plays.recent.mockResolvedValue([OLD_SHAPE]);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByText('60')).toHaveAttribute('data-outcome', 'won');
        expect(screen.getByText('40')).toHaveAttribute('data-outcome', 'lost');
        expect(screen.getByText('Mira')).toBeInTheDocument();
        expect(screen.queryByRole('img')).not.toBeInTheDocument();
        expect(screen.queryByText('Doppelsieg')).not.toBeInTheDocument();
    });

    it('shows a generic card with the Game Type name for an unknown Game Type and for broken Tichu details', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByText('Anderes Spiel')).toBeInTheDocument();
        expect(screen.getByText('Ivo').tagName).toBe('SPAN');
        expect(screen.getByText('Jule').tagName).toBe('EM');
        const broken = screen.getByText('Lea').closest('article')!;
        expect(within(broken).getByText('Tichu', { selector: 'span' })).toBeInTheDocument();
        expect(screen.getByText('Lea').tagName).toBe('EM');
        expect(screen.getByText('150')).toHaveAttribute('data-outcome', 'won');
    });

    it('lists the names of a generic card in seat order, comma-separated', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        const card = (await screen.findByText('Ivo')).closest('article');
        expect(card).toHaveTextContent('Ivo, Jule');
    });

    it('says Nothing recorded yet. for a Circle without Plays', async () => {
        plays.recent.mockResolvedValue([]);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByText('Noch nichts eingetragen.')).toBeInTheDocument();
    });

    it('shows an error line when the first load fails', async () => {
        plays.recent.mockRejectedValue(
            new ApiError({ code: UNKNOWN_ERROR_CODE, status: 500, field: null, message: 'boom' }),
        );
        renderApp('/c/freitagsrunde');

        expect(await screen.findByRole('alert')).toBeInTheDocument();
        expect(screen.queryByText('Noch nichts eingetragen.')).not.toBeInTheDocument();
    });

    it('retries a failed first load with Try again and then shows the list', async () => {
        plays.recent
            .mockRejectedValueOnce(
                new ApiError({
                    code: UNKNOWN_ERROR_CODE,
                    status: 500,
                    field: null,
                    message: 'boom',
                }),
            )
            .mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

        expect(await screen.findByText('Ivo')).toBeInTheDocument();
        expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    });

    it('links New Match to its screen, beside New Game', async () => {
        plays.recent.mockResolvedValue([]);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByRole('link', { name: 'Neues Match' })).toHaveAttribute(
            'href',
            '/c/freitagsrunde/tichu/match/new',
        );
        expect(screen.getByRole('link', { name: 'Neues Spiel' })).toBeInTheDocument();
        expect(screen.queryByText('Kommt bald')).not.toBeInTheDocument();
    });

    describe('refresh', () => {
        beforeEach(() => {
            // Background polling runs on the interval timer, so that one timer is faked too.
            vi.useRealTimers();
            vi.useFakeTimers({ toFake: ['Date', 'setInterval', 'clearInterval'] });
            vi.setSystemTime(NOW);
        });

        it('shows a Play that a poll finds 30 s later', async () => {
            plays.recent.mockResolvedValueOnce([]).mockResolvedValue([
                {
                    playId: 'play-6',
                    gameType: 'MAHJONG',
                    startedAt: new Date(2026, 10, 30, 11, 50),
                    participants: [
                        { seat: 0, participant: { kind: 'player', playerId: 'p-8', name: 'Nora' } },
                        { seat: 1, participant: { kind: 'guest', name: 'Otto' } },
                    ],
                    details: null,
                },
            ]);
            renderApp('/c/freitagsrunde');
            expect(await screen.findByText('Noch nichts eingetragen.')).toBeInTheDocument();

            await vi.advanceTimersByTimeAsync(30_000);

            expect(await screen.findByText('Nora')).toBeInTheDocument();
        });

        it('keeps the last list when a background poll fails', async () => {
            plays.recent.mockResolvedValueOnce(RECENT).mockRejectedValue(
                new ApiError({
                    code: UNKNOWN_ERROR_CODE,
                    status: 500,
                    field: null,
                    message: 'boom',
                }),
            );
            renderApp('/c/freitagsrunde');
            expect(await screen.findByText('Ivo')).toBeInTheDocument();

            await vi.advanceTimersByTimeAsync(30_000);

            await waitFor(() => expect(plays.recent).toHaveBeenCalledTimes(2));
            expect(screen.getByText('Ivo')).toBeInTheDocument();
            expect(screen.queryByRole('alert')).not.toBeInTheDocument();
        });
    });
});
