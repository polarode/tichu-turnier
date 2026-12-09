import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import { PlayersRepository } from '@/players-api/players.repository.ts';
import { RebelPrincessPlaysRepository } from '@/rebel-princess-api/rebel-princess-plays.repository.ts';
import type { RebelPrincessPlay } from '@/domain/rebel-princess-play.domain.ts';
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

/** A Play with two Rounds for the progress screen; the standings are the server's, not recomputed here. */
function playWithTwoRounds(): RebelPrincessPlay {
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
        ],
        rounds: [
            {
                number: 1,
                card: 'MASQUERADE_BALL',
                beschiss: false,
                recordedAt: new Date('2026-12-01T18:10:00Z'),
                seats: [
                    { seat: 0, proposals: 5, princess: null },
                    { seat: 1, proposals: 6, princess: null },
                    { seat: 2, proposals: 4, princess: null },
                ],
            },
            {
                number: 2,
                card: 'SINGLE_FAIRY',
                beschiss: false,
                recordedAt: new Date('2026-12-01T18:40:00Z'),
                seats: [
                    { seat: 0, proposals: 2, princess: null },
                    { seat: 1, proposals: 1, princess: null },
                    { seat: 2, proposals: 2, princess: null },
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

/** The Play the Circle starts with no Round yet, for the seats entered in the flow. */
function startedPlay(): RebelPrincessPlay {
    return {
        ...playWithTwoRounds(),
        rounds: [],
        standings: [],
    };
}

describe('mittag Rebel Princess new Play and progress', () => {
    beforeEach(() => {
        window.localStorage.clear();
        vi.resetAllMocks();
        auth.session.mockRejectedValue(noSession());
        players.list.mockResolvedValue([
            { id: 'p-1', name: 'Anna Berg' },
            { id: 'p-2', name: 'Bernd Koch' },
            { id: 'p-3', name: 'Carla Ruiz' },
        ]);
        circles.get.mockResolvedValue(shared);
    });

    /** Seats a Circle Player in the first empty seat. */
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

    it('starts a Play with two Players and a Guest and lands on its progress with three participants', async () => {
        plays.create.mockResolvedValue(startedPlay());
        plays.get.mockResolvedValue(startedPlay());
        renderApp('/c/freitagsrunde/rebel-princess/new');

        expect(
            await screen.findByRole('heading', { name: 'Neue Rebel-Princess-Partie' }),
        ).toBeInTheDocument();
        await userEvent.click(screen.getByRole('button', { name: 'Platz entfernen' }));
        await seatPlayer('Anna Berg');
        await seatGuest('Tom');
        await seatPlayer('Bernd Koch');
        await userEvent.click(screen.getByRole('button', { name: 'Partie starten' }));

        await waitFor(() =>
            expect(plays.create).toHaveBeenCalledWith('freitagsrunde', {
                seats: [annaSeat, tomSeat, berndSeat],
            }),
        );
        expect(await screen.findByText('Runden: 0')).toBeInTheDocument();
        const standings = screen.getByRole('table', { name: 'Stand' });
        // A header row and one row per seat.
        expect(within(standings).getAllByRole('row')).toHaveLength(4);
        expect(within(standings).getByText('Anna Berg')).toBeInTheDocument();
        expect(within(standings).getByText('Tom')).toBeInTheDocument();
        expect(within(standings).getByText('Bernd Koch')).toBeInTheDocument();
    });

    it('keeps Start disabled while a seat is still empty', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/new');

        await screen.findByRole('heading', { name: 'Neue Rebel-Princess-Partie' });
        await userEvent.click(screen.getByRole('button', { name: 'Platz entfernen' }));
        await seatPlayer('Anna Berg');
        await seatGuest('Tom');

        expect(screen.getByRole('button', { name: 'Partie starten' })).toBeDisabled();
        expect(plays.create).not.toHaveBeenCalled();
    });

    it('shows the standings lowest average first and the Rounds newest first', async () => {
        plays.get.mockResolvedValue(playWithTwoRounds());
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        const standings = await screen.findByRole('table', { name: 'Stand' });
        // The header row carries the column labels, so the seats start below it.
        const standingRows = within(standings)
            .getAllByRole('row')
            .slice(1)
            .map((row) => row.textContent ?? '');
        expect(standingRows).toHaveLength(3);
        expect(standingRows[0]).toContain('Tom');
        expect(standingRows[0]).toContain('1,5');
        expect(standingRows[1]).toContain('Bernd Koch');
        expect(standingRows[1]).toContain('3,0');
        expect(standingRows[2]).toContain('Anna Berg');
        expect(standingRows[2]).toContain('3,5');

        // Each card holds a list of its seats, so the cards are read from the outer list's children.
        const rounds = screen.getByRole('list', { name: 'Runden' });
        const roundCards = Array.from(rounds.children).map((card) => card.textContent ?? '');
        expect(roundCards).toHaveLength(2);
        expect(roundCards[0]).toContain('Runde 2');
        expect(roundCards[1]).toContain('Runde 1');
    });
});
