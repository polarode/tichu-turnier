import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import type { RebelPrincessPlay } from '@/domain/rebel-princess-play.domain.ts';
import {
    rebelPrincessRoundCorrectionDraftKey,
    writeRoundDraft,
} from '@/features/games/rebel-princess/round-draft.ts';
import { PlayersRepository } from '@/players-api/players.repository.ts';
import { PlaysRepository } from '@/plays-api/plays.repository.ts';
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

vi.mock('@/plays-api/plays.repository.ts', () => ({
    PlaysRepository: {
        latest: vi.fn(),
        recent: vi.fn(),
        running: vi.fn(),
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
const playsApi = vi.mocked(PlaysRepository);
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

/** A Play with the given number of Rounds, running unless a finished status is asked for. */
function playWithRounds(
    count: number,
    status: RebelPrincessPlay['status'] = 'RUNNING',
): RebelPrincessPlay {
    const rounds = Array.from({ length: count }, (_, index) => ({
        number: index + 1,
        card: 'MASQUERADE_BALL' as const,
        beschiss: false,
        recordedAt: new Date('2026-12-01T18:00:00Z'),
        seats: [
            { seat: 0, proposals: 5, princess: null },
            { seat: 1, proposals: 5, princess: null },
            { seat: 2, proposals: 4, princess: null },
        ],
    }));
    return {
        playId: 'play-2',
        status,
        startedAt: new Date('2026-12-01T18:00:00Z'),
        lastActivityAt: new Date('2026-12-01T18:40:00Z'),
        finishedAt: status === 'RUNNING' ? null : new Date('2026-12-01T19:00:00Z'),
        participants: [
            { seat: 0, participant: annaSeat },
            { seat: 1, participant: tomSeat },
            { seat: 2, participant: berndSeat },
        ],
        rounds,
        standings: [],
        winners: status === 'FINISHED' ? [{ seat: 1, participant: tomSeat }] : [],
    };
}

describe('mittag Rebel Princess Play menu and Round actions', () => {
    beforeEach(() => {
        window.localStorage.clear();
        vi.resetAllMocks();
        auth.session.mockRejectedValue(noSession());
        players.list.mockResolvedValue([]);
        playsApi.recent.mockResolvedValue([]);
        playsApi.running.mockResolvedValue([]);
        playsApi.latest.mockResolvedValue(null);
        circles.get.mockResolvedValue(shared);
    });

    const openMenu = async () => {
        await userEvent.click(await screen.findByRole('button', { name: 'Partie-Aktionen' }));
        return screen.getByRole('menu', { name: 'Partie-Aktionen' });
    };

    it('shows a Beschiss chip on the Round it was flagged for, and on no other', async () => {
        const play = playWithRounds(2);
        play.rounds[1] = { ...play.rounds[1]!, beschiss: true };
        plays.get.mockResolvedValue(play);
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        expect(await screen.findByText('Beschiss')).toBeInTheDocument();
        expect(screen.getAllByText('Beschiss')).toHaveLength(1);
    });

    it('offers only Discard in the menu of a running Play with no Round, and no Finish button', async () => {
        plays.get.mockResolvedValue(playWithRounds(0));
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        const menu = await openMenu();
        expect(
            within(menu).getByRole('menuitem', { name: 'Partie verwerfen' }),
        ).toBeInTheDocument();
        expect(
            within(menu).queryByRole('menuitem', { name: 'Partie beenden' }),
        ).not.toBeInTheDocument();
        expect(screen.queryByRole('button', { name: 'Partie beenden' })).not.toBeInTheDocument();
    });

    it('offers Finish in the menu of a running Play with two Rounds and finishes it after a confirmation', async () => {
        plays.get.mockResolvedValue(playWithRounds(2));
        plays.finish.mockResolvedValue(playWithRounds(2, 'FINISHED'));
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        await screen.findByText('Runden: 2');
        // The Play's answer replaces the cache and the Plays refetch; the next get answers finished.
        plays.get.mockResolvedValue(playWithRounds(2, 'FINISHED'));
        const menu = await openMenu();
        await userEvent.click(within(menu).getByRole('menuitem', { name: 'Partie beenden' }));

        const dialog = await screen.findByRole('dialog');
        expect(within(dialog).getByText('Partie beenden?')).toBeInTheDocument();
        await userEvent.click(within(dialog).getByRole('button', { name: 'Partie beenden' }));

        await waitFor(() => expect(plays.finish).toHaveBeenCalledWith('freitagsrunde', 'play-2'));
        expect(await screen.findByText('Beendet')).toBeInTheDocument();
    });

    it('offers Finish as a button of its own once the Play has one Round and finishes it from there', async () => {
        plays.get.mockResolvedValue(playWithRounds(1));
        plays.finish.mockResolvedValue(playWithRounds(1, 'FINISHED'));
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        await screen.findByText('Runden: 1');
        plays.get.mockResolvedValue(playWithRounds(1, 'FINISHED'));
        await userEvent.click(screen.getByRole('button', { name: 'Partie beenden' }));

        const dialog = await screen.findByRole('dialog');
        expect(within(dialog).getByText('Partie beenden?')).toBeInTheDocument();
        await userEvent.click(within(dialog).getByRole('button', { name: 'Partie beenden' }));

        await waitFor(() => expect(plays.finish).toHaveBeenCalledWith('freitagsrunde', 'play-2'));
        expect(await screen.findByText('Beendet')).toBeInTheDocument();
    });

    it('drops a stored Round correction when the Play is finished', async () => {
        plays.get.mockResolvedValue(playWithRounds(5));
        plays.finish.mockResolvedValue(playWithRounds(5, 'FINISHED'));
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        await screen.findByText('Runden: 5');
        const correctionKey = rebelPrincessRoundCorrectionDraftKey('freitagsrunde', 'play-2', 2);
        writeRoundDraft(correctionKey, {
            card: 'MASQUERADE_BALL',
            beschiss: false,
            seats: [
                { participant: annaSeat, proposals: '9', princess: null },
                { participant: tomSeat, proposals: '5', princess: null },
                { participant: berndSeat, proposals: '0', princess: null },
            ],
        });

        plays.get.mockResolvedValue(playWithRounds(5, 'FINISHED'));
        await userEvent.click(screen.getByRole('button', { name: 'Partie beenden' }));
        const dialog = await screen.findByRole('dialog');
        await userEvent.click(within(dialog).getByRole('button', { name: 'Partie beenden' }));

        await waitFor(() => expect(window.localStorage.getItem(correctionKey)).toBeNull());
    });

    it('keeps the Play running when the discard confirmation is cancelled', async () => {
        plays.get.mockResolvedValue(playWithRounds(2));
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        const menu = await openMenu();
        await userEvent.click(within(menu).getByRole('menuitem', { name: 'Partie verwerfen' }));
        const dialog = await screen.findByRole('dialog');
        await userEvent.click(within(dialog).getByRole('button', { name: 'Abbrechen' }));

        await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
        expect(plays.discard).not.toHaveBeenCalled();
        expect(screen.getByText('Läuft')).toBeInTheDocument();
    });

    it('discards a running Play with Rounds as abandoned after a confirmation and stays on it', async () => {
        plays.get.mockResolvedValue(playWithRounds(2));
        plays.discard.mockResolvedValue(playWithRounds(2, 'ABANDONED'));
        const router = renderApp('/c/freitagsrunde/rebel-princess/play-2').router;

        await screen.findByText('Runden: 2');
        plays.get.mockResolvedValue(playWithRounds(2, 'ABANDONED'));
        const menu = await openMenu();
        await userEvent.click(within(menu).getByRole('menuitem', { name: 'Partie verwerfen' }));
        const dialog = await screen.findByRole('dialog');
        await userEvent.click(within(dialog).getByRole('button', { name: 'Partie verwerfen' }));

        await waitFor(() => expect(plays.discard).toHaveBeenCalledWith('freitagsrunde', 'play-2'));
        expect(await screen.findByText('Abgebrochen')).toBeInTheDocument();
        expect(router.state.location.pathname).toBe('/c/freitagsrunde/rebel-princess/play-2');
    });

    it('discards a Play with no Round (204) and goes back to the Circle home', async () => {
        plays.get.mockResolvedValue(playWithRounds(0));
        plays.discard.mockResolvedValue(null);
        const router = renderApp('/c/freitagsrunde/rebel-princess/play-2').router;

        const menu = await openMenu();
        await userEvent.click(within(menu).getByRole('menuitem', { name: 'Partie verwerfen' }));
        const dialog = await screen.findByRole('dialog');
        expect(
            within(dialog).getByText('Es wurde nichts gespielt, also wird die Partie gelöscht.'),
        ).toBeInTheDocument();
        await userEvent.click(within(dialog).getByRole('button', { name: 'Partie verwerfen' }));

        await waitFor(() => expect(plays.discard).toHaveBeenCalledWith('freitagsrunde', 'play-2'));
        await waitFor(() => expect(router.state.location.pathname).toBe('/c/freitagsrunde'));
    });

    it('offers Reopen to the Owner of a finished Play and reopens it after a confirmation', async () => {
        circles.get.mockResolvedValue({ ...shared, access: 'OWNER' as const });
        plays.get.mockResolvedValue(playWithRounds(3, 'FINISHED'));
        plays.reopen.mockResolvedValue(playWithRounds(3));
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        await screen.findByText('Beendet');
        plays.get.mockResolvedValue(playWithRounds(3));
        const menu = await openMenu();
        await userEvent.click(within(menu).getByRole('menuitem', { name: 'Partie wieder öffnen' }));
        const dialog = await screen.findByRole('dialog');
        await userEvent.click(within(dialog).getByRole('button', { name: 'Partie wieder öffnen' }));

        await waitFor(() => expect(plays.reopen).toHaveBeenCalledWith('freitagsrunde', 'play-2'));
        expect(await screen.findByText('Läuft')).toBeInTheDocument();
    });

    it('shows no menu on a finished Play to a Shared Login', async () => {
        plays.get.mockResolvedValue(playWithRounds(3, 'FINISHED'));
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        await screen.findByText('Beendet');
        expect(screen.queryByRole('button', { name: 'Partie-Aktionen' })).not.toBeInTheDocument();
    });

    it('links each Round’s Edit to its round entry while the Play runs', async () => {
        plays.get.mockResolvedValue(playWithRounds(2));
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        await screen.findByText('Runden: 2');
        const editLinks = screen.getAllByRole('link', { name: 'Bearbeiten' });
        // The Rounds list newest first, so the first Edit is Round 2's.
        expect(editLinks[0]).toHaveAttribute(
            'href',
            '/c/freitagsrunde/rebel-princess/play-2/round/2',
        );
        expect(editLinks[1]).toHaveAttribute(
            'href',
            '/c/freitagsrunde/rebel-princess/play-2/round/1',
        );
    });

    it('deletes a Round after a confirmation', async () => {
        plays.get.mockResolvedValue(playWithRounds(2));
        plays.deleteRound.mockResolvedValue(playWithRounds(1));
        renderApp('/c/freitagsrunde/rebel-princess/play-2');

        await screen.findByText('Runden: 2');
        plays.get.mockResolvedValue(playWithRounds(1));
        const deleteButtons = screen.getAllByRole('button', { name: 'Löschen' });
        await userEvent.click(deleteButtons[0]!);

        const dialog = await screen.findByRole('dialog');
        expect(within(dialog).getByText('Runde löschen?')).toBeInTheDocument();
        await userEvent.click(within(dialog).getByRole('button', { name: 'Löschen' }));

        await waitFor(() =>
            expect(plays.deleteRound).toHaveBeenCalledWith('freitagsrunde', 'play-2', 2),
        );
        expect(await screen.findByText('Runden: 1')).toBeInTheDocument();
    });
});
