import { screen } from '@testing-library/react';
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

/** A Play seated by names in seat order. Seats 0–1 are Team 1, seats 2–3 Team 2. */
function seated(names: [string, string, string, string]) {
    return names.map((name, seat) => ({
        seat,
        participant:
            seat % 2 === 1
                ? { kind: 'guest' as const, name }
                : { kind: 'player' as const, playerId: `p-${seat}`, name },
    }));
}

const tichuWithScores = (
    playId: string,
    startedAt: Date,
    names: [string, string, string, string],
    scores: [number, number],
): RecentPlay => ({
    playId,
    gameType: 'TICHU',
    startedAt,
    participants: seated(names),
    details: {
        beschiss: false,
        teams: [
            { baseScore: 50, score: scores[0] },
            { baseScore: 50, score: scores[1] },
        ],
    },
});

const RECENT: RecentPlay[] = [
    tichuWithScores(
        'play-1',
        new Date(2026, 10, 30, 9, 15),
        ['Anna', 'Ben', 'Carl', 'Dora'],
        [150, -50],
    ),
    {
        playId: 'play-2',
        gameType: 'MAHJONG',
        startedAt: new Date(2026, 10, 30, 8, 0),
        participants: [
            // Listed out of seat order on purpose: the summary reads them by seat.
            { seat: 1, participant: { kind: 'guest', name: 'Jule' } },
            { seat: 0, participant: { kind: 'player', playerId: 'p-9', name: 'Ivo' } },
        ],
        details: { rounds: 3 },
    },
    tichuWithScores(
        'play-3',
        new Date(2026, 10, 29, 22, 5),
        ['Eva', 'Finn', 'Gil', 'Hanna'],
        [100, 100],
    ),
    {
        playId: 'play-4',
        gameType: 'TICHU',
        startedAt: new Date(2026, 10, 29, 20, 0),
        participants: seated(['Kai', 'Lea', 'Mo', 'Nia']),
        details: { beschiss: 'nein' },
    },
];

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

    it('shows a Tichu Play with both teams and their scores, the winning team in bold', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByText('Anna & Ben 150')).toBeInTheDocument();
        expect(screen.getByText('Anna & Ben 150').tagName).toBe('STRONG');
        expect(screen.getByText('Carl & Dora −50').tagName).toBe('SPAN');
    });

    it('shows no bold team on a tie', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByText('Eva & Finn 100')).toBeInTheDocument();
        expect(screen.getByText('Eva & Finn 100').tagName).toBe('SPAN');
        expect(screen.getByText('Gil & Hanna 100').tagName).toBe('SPAN');
    });

    it('shows the names for an unknown Game Type and for broken Tichu details, and keeps the other rows', async () => {
        plays.recent.mockResolvedValue(RECENT);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByText('Ivo · Jule')).toBeInTheDocument();
        expect(screen.getByText('Kai · Lea · Mo · Nia')).toBeInTheDocument();
        expect(screen.getByText('Anna & Ben 150').tagName).toBe('STRONG');
    });

    it('says Nothing recorded yet. for a Circle without Plays', async () => {
        plays.recent.mockResolvedValue([]);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByText('Noch nichts eingetragen.')).toBeInTheDocument();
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

        expect(await screen.findByText('Ivo · Jule')).toBeInTheDocument();
        expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    });

    it('shows an error line when the first load fails', async () => {
        plays.recent.mockRejectedValue(
            new ApiError({ code: UNKNOWN_ERROR_CODE, status: 500, field: null, message: 'boom' }),
        );
        renderApp('/c/freitagsrunde');

        expect(await screen.findByRole('alert')).toBeInTheDocument();
        expect(screen.queryByText('Noch nichts eingetragen.')).not.toBeInTheDocument();
    });

    it('shows New Match disabled, with a Coming soon caption under it', async () => {
        plays.recent.mockResolvedValue([]);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByRole('button', { name: 'Neues Match' })).toBeDisabled();
        expect(screen.getByText('Kommt bald')).toBeInTheDocument();
        expect(screen.getByRole('button', { name: 'Neues Match' })).toHaveAccessibleDescription(
            'Kommt bald',
        );
    });

    describe('refresh', () => {
        beforeEach(() => {
            // Background polling runs on the interval timer, so that one timer is faked too.
            vi.useRealTimers();
            vi.useFakeTimers({ toFake: ['Date', 'setInterval', 'clearInterval'] });
            vi.setSystemTime(NOW);
        });

        it('shows a Play that a poll finds 30 s later', async () => {
            plays.recent
                .mockResolvedValueOnce([])
                .mockResolvedValue([
                    tichuWithScores(
                        'play-5',
                        new Date(2026, 10, 30, 11, 50),
                        ['Nora', 'Otto', 'Paul', 'Rita'],
                        [60, -60],
                    ),
                ]);
            renderApp('/c/freitagsrunde');
            expect(await screen.findByText('Noch nichts eingetragen.')).toBeInTheDocument();

            await vi.advanceTimersByTimeAsync(30_000);

            expect(await screen.findByText('Nora & Otto 60')).toBeInTheDocument();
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
            expect(await screen.findByText('Ivo · Jule')).toBeInTheDocument();

            await vi.advanceTimersByTimeAsync(30_000);

            expect(screen.getByText('Ivo · Jule')).toBeInTheDocument();
            expect(screen.queryByRole('alert')).not.toBeInTheDocument();
        });
    });
});
