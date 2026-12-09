import { screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import type { RebelPrincessPlay } from '@/domain/rebel-princess-play.domain.ts';
import { PlayersRepository } from '@/players-api/players.repository.ts';
import { RebelPrincessPlaysRepository } from '@/rebel-princess-api/rebel-princess-plays.repository.ts';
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

vi.mock('@/rebel-princess-api/rebel-princess-plays.repository.ts', () => ({
    RebelPrincessPlaysRepository: {
        create: vi.fn(),
        get: vi.fn(),
        recordRound: vi.fn(),
        correctRound: vi.fn(),
        deleteRound: vi.fn(),
        finish: vi.fn(),
        discard: vi.fn(),
        reopen: vi.fn(),
    },
}));

const auth = vi.mocked(AuthRepository);
const circles = vi.mocked(CirclesRepository);
const players = vi.mocked(PlayersRepository);
const plays = vi.mocked(RebelPrincessPlaysRepository);

const annaSeat = { kind: 'player' as const, playerId: 'p-1', name: 'Anna Berg' };
const berndSeat = { kind: 'player' as const, playerId: 'p-2', name: 'Bernd Koch' };
const tomSeat = { kind: 'guest' as const, name: 'Tom' };
const carlaSeat = { kind: 'player' as const, playerId: 'p-3', name: 'Carla Ruiz' };

const noSession = () =>
    new ApiError({ code: 'UNAUTHENTICATED', status: 401, field: null, message: 'no session' });

const shared = {
    id: 'c-1',
    slug: 'freitagsrunde',
    name: 'Freitagsrunde',
    access: 'SHARED_LOGIN' as const,
};

/**
 * A running Play over two Rounds: Tom carries the fewest Proposals per Round, Anna the most, and
 * Carla sat no Round at all, so she has no standing.
 */
function playWithStandings(): RebelPrincessPlay {
    return {
        playId: 'play-2',
        status: 'RUNNING',
        startedAt: new Date('2026-12-01T18:00:00Z'),
        lastActivityAt: new Date('2026-12-01T18:40:00Z'),
        finishedAt: null,
        participants: [
            { seat: 0, participant: annaSeat },
            { seat: 1, participant: tomSeat },
            { seat: 2, participant: berndSeat },
            { seat: 3, participant: carlaSeat },
        ],
        rounds: [
            {
                number: 1,
                card: 'MASQUERADE_BALL',
                beschiss: false,
                recordedAt: new Date('2026-12-01T18:20:00Z'),
                seats: [
                    { seat: 0, proposals: 4, princess: null },
                    { seat: 1, proposals: 2, princess: null },
                    { seat: 2, proposals: 3, princess: null },
                ],
            },
            {
                number: 2,
                card: 'ROYAL_DECREE',
                beschiss: false,
                recordedAt: new Date('2026-12-01T18:40:00Z'),
                seats: [
                    { seat: 0, proposals: 3, princess: null },
                    { seat: 1, proposals: 1, princess: null },
                    { seat: 2, proposals: 3, princess: null },
                ],
            },
        ],
        standings: [
            { seat: 0, total: 7, roundsPlayed: 2, average: 3.5 },
            { seat: 1, total: 3, roundsPlayed: 2, average: 1.5 },
            { seat: 2, total: 6, roundsPlayed: 2, average: 3 },
        ],
        winners: [],
    };
}

describe('mittag Rebel Princess standings', () => {
    beforeEach(() => {
        window.localStorage.clear();
        vi.resetAllMocks();
        auth.session.mockRejectedValue(noSession());
        players.list.mockResolvedValue([]);
        circles.get.mockResolvedValue(shared);
        plays.get.mockResolvedValue(playWithStandings());
    });

    /** The standings table's seat rows, the header row left out. */
    async function standingRows() {
        const table = await screen.findByRole('table', { name: 'Stand' });
        return within(table).getAllByRole('row').slice(1);
    }

    it('ranks the seats by Proposals per Round, the fewest first', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        const rows = (await standingRows()).map((row) => row.textContent ?? '');
        expect(rows).toHaveLength(4);
        expect(rows[0]).toContain('Tom');
        expect(rows[1]).toContain('Bernd Koch');
        expect(rows[2]).toContain('Anna Berg');
        expect(rows[3]).toContain('Carla Ruiz');
    });

    it('marks the leading seat with a crown and a bold average, and no other', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        const rows = await standingRows();
        const leader = within(rows[0]!).getByRole('img', { name: 'Führt' });
        expect(leader).toBeInTheDocument();
        expect(within(rows[0]!).getByText('1,5')).toHaveClass('font-semibold');
        for (const row of rows.slice(1)) {
            expect(within(row).queryByRole('img', { name: 'Führt' })).not.toBeInTheDocument();
        }
    });

    it('reads the totals and the averages beside the seats and dashes a seat without a Round', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        const rows = await standingRows();
        expect(within(rows[0]!).getByText('3')).toBeInTheDocument();
        expect(within(rows[0]!).getByText('1,5')).toBeInTheDocument();
        expect(within(rows[3]!).getByText('Carla Ruiz').tagName).toBe('SPAN');
        // The seat that sat no Round keeps its row but shows no figures.
        expect(within(rows[3]!).getAllByText('–')).toHaveLength(2);
        // A Guest reads italic, as it does everywhere else.
        expect(within(rows[0]!).getByText('Tom').tagName).toBe('EM');
    });
});
