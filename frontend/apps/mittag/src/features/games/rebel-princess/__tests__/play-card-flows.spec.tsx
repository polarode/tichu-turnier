import { screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import type { ListedPlay } from '@/domain/play.domain.ts';
import { PlaysRepository } from '@/plays-api/plays.repository.ts';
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

vi.mock('@/plays-api/plays.repository.ts', () => ({
    PlaysRepository: {
        latest: vi.fn(),
        recent: vi.fn(),
        running: vi.fn(),
    },
}));

const auth = vi.mocked(AuthRepository);
const circles = vi.mocked(CirclesRepository);
const playsApi = vi.mocked(PlaysRepository);

const noSession = () =>
    new ApiError({ code: 'UNAUTHENTICATED', status: 401, field: null, message: 'no session' });

const shared = {
    id: 'c-1',
    slug: 'freitagsrunde',
    name: 'Freitagsrunde',
    access: 'SHARED_LOGIN' as const,
};

/** Seats 0 to 2 are Players, seat 3 is a Guest, so both kinds show on the card. */
function seated(names: [string, string, string, string]): ListedPlay['participants'] {
    return names.map((name, seat) => ({
        seat,
        participant:
            seat === 3
                ? { kind: 'guest' as const, name }
                : { kind: 'player' as const, playerId: `p-${seat}`, name },
    }));
}

/** Anna 12, Bernd 9, Carl 7, Tom 2 over three Rounds: Anna wins. */
const STANDINGS = [
    { seat: 0, total: 12, roundsPlayed: 3, average: 4 },
    { seat: 1, total: 9, roundsPlayed: 3, average: 3 },
    { seat: 2, total: 7, roundsPlayed: 3, average: 2.3333333333333335 },
    { seat: 3, total: 2, roundsPlayed: 3, average: 0.6666666666666666 },
];

/** A finished Play: three Rounds, Anna the only winner. */
const FINISHED: ListedPlay = {
    playId: 'play-rp-1',
    gameType: 'REBEL_PRINCESS',
    startedAt: new Date(2026, 10, 30, 19, 0),
    lastActivityAt: new Date(2026, 10, 30, 21, 15),
    participants: seated(['Anna', 'Bernd', 'Carl', 'Tom']),
    details: { status: 'FINISHED', roundCount: 3, standings: STANDINGS, winnerSeats: [0] },
};

/** A finished Play in which Anna and Carl tie for the win. */
const TIED: ListedPlay = {
    ...FINISHED,
    playId: 'play-rp-2',
    details: { status: 'FINISHED', roundCount: 5, standings: STANDINGS, winnerSeats: [0, 2] },
};

/** A Play that was abandoned after one Round: no winners, so no total is emphasised. */
const ABANDONED: ListedPlay = {
    ...FINISHED,
    playId: 'play-rp-3',
    details: { status: 'ABANDONED', roundCount: 1, standings: STANDINGS, winnerSeats: [] },
};

/** The details of a Play whose fourth seat has sat in no Round, so its total reads 0. */
const RUNNING_DETAILS = {
    status: 'RUNNING',
    roundCount: 2,
    standings: [
        { seat: 0, total: 8, roundsPlayed: 2, average: 4 },
        { seat: 1, total: 5, roundsPlayed: 2, average: 2.5 },
        { seat: 2, total: 3, roundsPlayed: 2, average: 1.5 },
    ],
    winnerSeats: [],
};

/** A running Play whose fourth seat has sat in no Round, so its total reads 0. */
const RUNNING: ListedPlay = {
    playId: 'play-rp-4',
    gameType: 'REBEL_PRINCESS',
    startedAt: new Date(2026, 10, 30, 20, 0),
    lastActivityAt: new Date(2026, 10, 30, 21, 40),
    participants: seated(['Dora', 'Emil', 'Fine', 'Gustav']),
    details: RUNNING_DETAILS,
};

describe('Rebel Princess Play card on the Circle home', () => {
    beforeEach(() => {
        window.localStorage.clear();
        vi.resetAllMocks();
        auth.session.mockRejectedValue(noSession());
        circles.get.mockResolvedValue(shared);
        playsApi.latest.mockResolvedValue(null);
        playsApi.running.mockResolvedValue([]);
    });

    it('links a finished Play to its progress and shows the time of its last Round', async () => {
        playsApi.recent.mockResolvedValue([FINISHED]);
        renderApp('/c/freitagsrunde');

        const card = await screen.findByRole('link', { name: /Rebel Princess/ });
        expect(card).toHaveAttribute('href', '/c/freitagsrunde/rebel-princess/play-rp-1');
        expect(within(card).getByText('21:15')).toBeInTheDocument();
    });

    it('shows the status and the Game Type as chips, the Round count as the card footer', async () => {
        playsApi.recent.mockResolvedValue([FINISHED]);
        renderApp('/c/freitagsrunde');

        const card = await screen.findByRole('link', { name: /Rebel Princess/ });
        expect(within(card).getByText('Beendet')).toBeInTheDocument();
        expect(within(card).getByText('Rebel Princess', { selector: 'span' })).toBeInTheDocument();
        expect(within(card).getByText('3 Runden')).toBeInTheDocument();
    });

    it('gives every participant a column in seat order, its name above its total', async () => {
        playsApi.recent.mockResolvedValue([FINISHED]);
        renderApp('/c/freitagsrunde');

        const card = await screen.findByRole('link', { name: /Rebel Princess/ });
        const names = within(card)
            .getAllByText(/^(Anna|Bernd|Carl|Tom)$/)
            .map((name) => name.textContent);
        expect(names).toEqual(['Anna', 'Bernd', 'Carl', 'Tom']);
        expect(card).toHaveTextContent('Anna12');
        expect(card).toHaveTextContent('Tom2');
        expect(within(card).getByText('Tom').tagName).toBe('EM');
        expect(within(card).getByText('Anna').tagName).toBe('SPAN');
    });

    it('marks the winner bold and in the success colour, the others regular', async () => {
        playsApi.recent.mockResolvedValue([FINISHED]);
        renderApp('/c/freitagsrunde');

        const card = await screen.findByRole('link', { name: /Rebel Princess/ });
        const winner = within(card).getByText('Anna').closest('[data-winner]') as HTMLElement;
        expect(winner).toHaveTextContent('Anna12');
        expect(within(winner).getByText('12')).toHaveClass('font-bold');
        expect(within(winner).getByText('12')).toHaveClass('text-success');
        expect(within(card).getByText('Bernd').closest('[data-winner]')).toBeNull();
    });

    it('marks every winner of a tie, which shares the top total', async () => {
        playsApi.recent.mockResolvedValue([TIED]);
        renderApp('/c/freitagsrunde');

        const card = await screen.findByRole('link', { name: /Rebel Princess/ });
        expect(within(card).getByText('Carl').closest('[data-winner]')).toHaveTextContent('Carl7');
        expect(within(card).getByText('5 Runden')).toBeInTheDocument();
    });

    it('keeps every total plain on an abandoned Play and counts one Round in the singular', async () => {
        playsApi.recent.mockResolvedValue([ABANDONED]);
        renderApp('/c/freitagsrunde');

        const card = await screen.findByRole('link', { name: /Rebel Princess/ });
        expect(within(card).getByText('Abgebrochen')).toBeInTheDocument();
        expect(within(card).getByText('1 Runde')).toBeInTheDocument();
        for (const name of ['Anna', 'Bernd', 'Carl', 'Tom']) {
            expect(within(card).getByText(name).closest('[data-winner]')).toBeNull();
        }
    });

    it('keeps a running Play plain even when it carries winner seats', async () => {
        playsApi.running.mockResolvedValue([
            { ...RUNNING, details: { ...RUNNING_DETAILS, winnerSeats: [1] } },
        ]);
        playsApi.recent.mockResolvedValue([]);
        renderApp('/c/freitagsrunde');

        const card = await screen.findByRole('link', { name: /Rebel Princess/ });
        for (const name of ['Dora', 'Emil', 'Fine', 'Gustav']) {
            expect(within(card).getByText(name).closest('[data-winner]')).toBeNull();
        }
    });

    it('pins a running Play at the top with its status and counts a seat without a Round as 0', async () => {
        playsApi.running.mockResolvedValue([RUNNING]);
        playsApi.recent.mockResolvedValue([]);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByRole('heading', { name: 'Läuft gerade' })).toBeInTheDocument();
        const card = screen.getByRole('link', { name: /Rebel Princess/ });
        expect(card).toHaveAttribute('href', '/c/freitagsrunde/rebel-princess/play-rp-4');
        expect(within(card).getByText('Läuft')).toBeInTheDocument();
        expect(within(card).getByText('21:40')).toBeInTheDocument();
        expect(card).toHaveTextContent('Dora8');
        expect(card).toHaveTextContent('Gustav0');
        for (const name of ['Dora', 'Emil', 'Fine', 'Gustav']) {
            expect(within(card).getByText(name).closest('[data-winner]')).toBeNull();
        }
    });

    it('shows a running and a finished Play next to a Tichu Play', async () => {
        playsApi.running.mockResolvedValue([RUNNING]);
        playsApi.recent.mockResolvedValue([
            FINISHED,
            {
                playId: 'play-t1',
                gameType: 'TICHU',
                startedAt: new Date(2026, 10, 30, 18, 0),
                lastActivityAt: new Date(2026, 10, 30, 18, 0),
                participants: seated(['Anna', 'Bernd', 'Carl', 'Tom']),
                details: {
                    teams: [
                        { baseScore: 50, score: 150 },
                        { baseScore: 40, score: -50 },
                    ],
                    seats: [
                        { seat: 0, position: 1, call: 'NONE', bombs: 0 },
                        { seat: 1, position: 4, call: 'NONE', bombs: 0 },
                        { seat: 2, position: 2, call: 'NONE', bombs: 0 },
                        { seat: 3, position: 3, call: 'NONE', bombs: 0 },
                    ],
                },
            },
        ]);
        renderApp('/c/freitagsrunde');

        expect(await screen.findByText('Läuft')).toBeInTheDocument();
        expect(screen.getByText('Beendet')).toBeInTheDocument();
        expect(screen.getByText('Tichu', { selector: 'span' })).toBeInTheDocument();
        expect(screen.getByText('150')).toBeInTheDocument();
    });

    it('falls back to the generic card with the Game Type chip when the details cannot be read', async () => {
        playsApi.recent.mockResolvedValue([
            { ...FINISHED, details: { status: 'FINISHED', roundCount: 'drei' } },
        ]);
        renderApp('/c/freitagsrunde');

        const card = (await screen.findByText('Anna')).closest('article')!;
        expect(within(card).getByText('Rebel Princess', { selector: 'span' })).toBeInTheDocument();
        expect(card).toHaveTextContent('Anna, Bernd, Carl, Tom');
        expect(screen.queryByRole('link', { name: /Rebel Princess/ })).not.toBeInTheDocument();
    });
});
