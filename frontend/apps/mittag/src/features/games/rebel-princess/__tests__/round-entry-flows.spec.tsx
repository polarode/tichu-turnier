import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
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

const noSession = () =>
    new ApiError({ code: 'UNAUTHENTICATED', status: 401, field: null, message: 'no session' });

const shared = {
    id: 'c-1',
    slug: 'freitagsrunde',
    name: 'Freitagsrunde',
    access: 'SHARED_LOGIN' as const,
};

/** A running Play with one Round: Anna carries Cinderella, Tom no Princess, Bernd Snow White. */
function playWithOneRound(): RebelPrincessPlay {
    return {
        playId: 'play-2',
        status: 'RUNNING',
        startedAt: new Date('2026-12-01T18:00:00Z'),
        lastActivityAt: new Date('2026-12-01T18:10:00Z'),
        finishedAt: null,
        participants: [
            { seat: 0, participant: annaSeat },
            { seat: 1, participant: tomSeat },
            { seat: 2, participant: berndSeat },
        ],
        rounds: [
            {
                number: 1,
                card: 'MASQUERADE_BALL',
                recordedAt: new Date('2026-12-01T18:10:00Z'),
                seats: [
                    { seat: 0, proposals: 5, princess: 'CINDERELLA' },
                    { seat: 1, proposals: 6, princess: null },
                    { seat: 2, proposals: 4, princess: 'SNOW_WHITE' },
                ],
            },
        ],
        standings: [],
        winners: [],
    };
}

describe('mittag Rebel Princess Round entry', () => {
    beforeEach(() => {
        window.localStorage.clear();
        vi.resetAllMocks();
        auth.session.mockRejectedValue(noSession());
        players.list.mockResolvedValue([]);
        circles.get.mockResolvedValue(shared);
        plays.get.mockResolvedValue(playWithOneRound());
    });

    /** Fills the Proposals field of the seat with the given name. */
    async function propose(name: string, value: string) {
        const input = await screen.findByLabelText(`Anträge von ${name}`);
        await userEvent.clear(input);
        await userEvent.type(input, value);
    }

    async function pickCard(card: string) {
        await userEvent.selectOptions(await screen.findByLabelText('Rundenkarte'), card);
    }

    const saveButton = () => screen.getByRole('button', { name: 'Runde speichern' });

    it('keeps Save disabled until the card and every seat’s Proposals are filled', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        expect(saveButton()).toBeDisabled();
        await pickCard('MASQUERADE_BALL');
        await propose('Anna Berg', '5');
        await propose('Tom', '5');
        expect(saveButton()).toBeDisabled();
        await propose('Bernd Koch', '4');
        expect(saveButton()).toBeEnabled();
    });

    it('keeps Save disabled and shows the allowed sum when the Proposals add up outside the range', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        await pickCard('MASQUERADE_BALL');
        await propose('Anna Berg', '5');
        await propose('Tom', '6');
        await propose('Bernd Koch', '4');

        expect(screen.getByText('Summe 15 — genau 14 erlaubt')).toBeInTheDocument();
        expect(saveButton()).toBeDisabled();
    });

    it('records a valid Round with its card, seats, Proposals and Princesses, then returns to the progress', async () => {
        plays.recordRound.mockResolvedValue(playWithOneRound());
        const router = renderApp('/c/freitagsrunde/rebel-princess/play-2/round').router;

        await screen.findByRole('heading', { name: 'Runde 2' });
        await pickCard('MASQUERADE_BALL');
        await propose('Anna Berg', '5');
        await propose('Tom', '5');
        await propose('Bernd Koch', '4');
        await userEvent.click(saveButton());

        await waitFor(() =>
            expect(plays.recordRound).toHaveBeenCalledWith('freitagsrunde', 'play-2', {
                card: 'MASQUERADE_BALL',
                seats: [
                    { participant: annaSeat, proposals: 5, princess: 'CINDERELLA' },
                    { participant: tomSeat, proposals: 5, princess: null },
                    { participant: berndSeat, proposals: 4, princess: 'SNOW_WHITE' },
                ],
            }),
        );
        await waitFor(() =>
            expect(router.state.location.pathname).toBe('/c/freitagsrunde/rebel-princess/play-2'),
        );
    });

    it('preselects each seat’s Princess from its most recent Round', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        expect(screen.getByLabelText('Prinzessin von Anna Berg')).toHaveValue('CINDERELLA');
        expect(screen.getByLabelText('Prinzessin von Tom')).toHaveValue('');
        expect(screen.getByLabelText('Prinzessin von Bernd Koch')).toHaveValue('SNOW_WHITE');
    });
});
