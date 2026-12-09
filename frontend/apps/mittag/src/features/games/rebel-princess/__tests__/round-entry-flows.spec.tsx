import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import type { RebelPrincessPlay } from '@/domain/rebel-princess-play.domain.ts';
import {
    readRoundDraft,
    rebelPrincessRoundDraftKey,
} from '@/features/games/rebel-princess/round-draft.ts';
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
                beschiss: false,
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

/** A running Play with four seats and one Round, so a middle seat can be dropped from the line-up. */
function playWithFourSeats(): RebelPrincessPlay {
    return {
        playId: 'play-2',
        status: 'RUNNING',
        startedAt: new Date('2026-12-01T18:00:00Z'),
        lastActivityAt: new Date('2026-12-01T18:10:00Z'),
        finishedAt: null,
        participants: [
            { seat: 0, participant: annaSeat },
            { seat: 1, participant: berndSeat },
            { seat: 2, participant: tomSeat },
            { seat: 3, participant: carlaSeat },
        ],
        rounds: [
            {
                number: 1,
                card: 'MASQUERADE_BALL',
                beschiss: false,
                recordedAt: new Date('2026-12-01T18:10:00Z'),
                seats: [
                    { seat: 0, proposals: 5, princess: 'CINDERELLA' },
                    { seat: 1, proposals: 4, princess: null },
                    { seat: 2, proposals: 3, princess: null },
                    { seat: 3, proposals: 3, princess: null },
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

    /** Picks the Round Card the picker offers under the given name, e.g. `(c) Maskenball`. */
    async function pickCard(optionName: string, label = 'Rundenkarte') {
        await userEvent.click(await screen.findByRole('combobox', { name: label }));
        await userEvent.click(await screen.findByRole('option', { name: optionName }));
    }

    const saveButton = () => screen.getByRole('button', { name: 'Runde speichern' });

    it('offers every Round Card under the letter printed on it, then its name', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        const picker = screen.getByRole('combobox', { name: 'Rundenkarte' });
        // No card yet, so the closed picker says what to do.
        expect(picker).toHaveTextContent('Rundenkarte wählen');

        await userEvent.click(picker);
        expect(screen.getByRole('option', { name: '(a) Es war einmal …' })).toBeInTheDocument();
        // The expansion's cards carry two letters.
        expect(screen.getByRole('option', { name: '(eg) Die alte Leier' })).toBeInTheDocument();
    });

    it('shows the sum and what the card allows as soon as the card is picked', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        // Without a card there is nothing to check the Proposals against.
        expect(screen.queryByText(/^Summe /)).not.toBeInTheDocument();
        await pickCard('(c) Maskenball');
        // Nothing entered counts as 0, so the sum is there before the first Proposal is typed.
        expect(screen.getByText('Summe 0 — genau 14 erlaubt')).toBeInTheDocument();
        await propose('Anna Berg', '7');
        expect(screen.getByText('Summe 7 — genau 14 erlaubt')).toBeInTheDocument();
    });

    it('keeps Save disabled until the Proposals add up to what the card allows', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        expect(saveButton()).toBeDisabled();
        await pickCard('(c) Maskenball');
        await propose('Anna Berg', '5');
        await propose('Tom', '5');
        expect(saveButton()).toBeDisabled();
        await propose('Bernd Koch', '4');
        expect(saveButton()).toBeEnabled();
    });

    it('records the seats left blank as 0 Proposals', async () => {
        plays.recordRound.mockResolvedValue(playWithOneRound());
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        await pickCard('(c) Maskenball');
        await propose('Anna Berg', '7');
        await propose('Tom', '7');
        // Bernd's field stays blank: no entry is 0 Proposals, and 7 + 7 is the 14 the card asks for.
        expect(screen.getByText('Summe 14 — genau 14 erlaubt')).toBeInTheDocument();
        expect(saveButton()).toBeEnabled();
        await userEvent.click(saveButton());

        await waitFor(() =>
            expect(plays.recordRound).toHaveBeenCalledWith('freitagsrunde', 'play-2', {
                card: 'MASQUERADE_BALL',
                beschiss: false,
                seats: [
                    { participant: annaSeat, proposals: 7, princess: 'CINDERELLA' },
                    { participant: tomSeat, proposals: 7, princess: null },
                    { participant: berndSeat, proposals: 0, princess: 'SNOW_WHITE' },
                ],
            }),
        );
    });

    it('keeps Save disabled and shows the allowed sum when the Proposals add up outside the range', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        await pickCard('(c) Maskenball');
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
        await pickCard('(c) Maskenball');
        await propose('Anna Berg', '5');
        await propose('Tom', '5');
        await propose('Bernd Koch', '4');
        await userEvent.click(saveButton());

        await waitFor(() =>
            expect(plays.recordRound).toHaveBeenCalledWith('freitagsrunde', 'play-2', {
                card: 'MASQUERADE_BALL',
                beschiss: false,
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

    it('marks the Round Beschiss from the entry screen and records the mark with it', async () => {
        plays.recordRound.mockResolvedValue(playWithOneRound());
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        const mark = screen.getByRole('button', { name: 'Beschiss' });
        expect(mark).toHaveAttribute('aria-pressed', 'false');
        await userEvent.click(mark);
        expect(mark).toHaveAttribute('aria-pressed', 'true');

        await pickCard('(c) Maskenball');
        await propose('Anna Berg', '5');
        await propose('Tom', '5');
        await propose('Bernd Koch', '4');
        await userEvent.click(saveButton());

        await waitFor(() =>
            expect(plays.recordRound).toHaveBeenCalledWith('freitagsrunde', 'play-2', {
                card: 'MASQUERADE_BALL',
                beschiss: true,
                seats: [
                    { participant: annaSeat, proposals: 5, princess: 'CINDERELLA' },
                    { participant: tomSeat, proposals: 5, princess: null },
                    { participant: berndSeat, proposals: 4, princess: 'SNOW_WHITE' },
                ],
            }),
        );
    });

    it('opens the correction of a Beschiss Round with the mark pressed, and a click clears it', async () => {
        const play = playWithOneRound();
        // Masquerade Ball asks for exactly 14, so the stored Round is saved as 5 + 5 + 4.
        play.rounds[0] = {
            ...play.rounds[0]!,
            beschiss: true,
            seats: [
                { seat: 0, proposals: 5, princess: 'CINDERELLA' },
                { seat: 1, proposals: 5, princess: null },
                { seat: 2, proposals: 4, princess: 'SNOW_WHITE' },
            ],
        };
        plays.get.mockResolvedValue(play);
        plays.correctRound.mockResolvedValue(play);
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round/1');

        await screen.findByRole('heading', { name: 'Runde 1 bearbeiten' });
        const mark = screen.getByRole('button', { name: 'Beschiss ✓' });
        expect(mark).toHaveAttribute('aria-pressed', 'true');
        await userEvent.click(mark);
        expect(mark).toHaveAttribute('aria-pressed', 'false');

        await userEvent.click(screen.getByRole('button', { name: 'Änderungen speichern' }));

        await waitFor(() =>
            expect(plays.correctRound).toHaveBeenCalledWith(
                'freitagsrunde',
                'play-2',
                1,
                expect.objectContaining({ beschiss: false }),
            ),
        );
    });

    it('shows each seat’s carried Princess under its name, without a field of its own', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        expect(screen.getByText('Aschenputtel')).toBeInTheDocument();
        expect(screen.getByText('Schneewittchen')).toBeInTheDocument();
        expect(screen.getByText('Keine Prinzessin')).toBeInTheDocument();
        // Switching a Princess moved behind the seat's menu, so it is no field of the form.
        expect(screen.queryByRole('combobox', { name: /Prinzessin/ })).not.toBeInTheDocument();
    });

    it('changes a seat’s Princess through the seat menu and records it', async () => {
        plays.recordRound.mockResolvedValue(playWithOneRound());
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        await userEvent.click(screen.getByRole('button', { name: 'Aktionen für Platz 1' }));
        await userEvent.click(screen.getByRole('menuitem', { name: 'Prinzessin ändern …' }));
        const dialog = await screen.findByRole('dialog', { name: 'Prinzessin von Anna Berg' });
        await userEvent.click(within(dialog).getByRole('button', { name: 'Dornröschen' }));
        await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

        expect(screen.getByText('Dornröschen')).toBeInTheDocument();
        expect(screen.queryByText('Aschenputtel')).not.toBeInTheDocument();

        await pickCard('(c) Maskenball');
        await propose('Anna Berg', '5');
        await propose('Tom', '5');
        await propose('Bernd Koch', '4');
        await userEvent.click(saveButton());

        await waitFor(() =>
            expect(plays.recordRound).toHaveBeenCalledWith('freitagsrunde', 'play-2', {
                card: 'MASQUERADE_BALL',
                beschiss: false,
                seats: [
                    { participant: annaSeat, proposals: 5, princess: 'SLEEPING_BEAUTY' },
                    { participant: tomSeat, proposals: 5, princess: null },
                    { participant: berndSeat, proposals: 4, princess: 'SNOW_WHITE' },
                ],
            }),
        );
    });

    it('records a Sum Enchanted Evening Round below the usual total when Princes were laid aside', async () => {
        plays.recordRound.mockResolvedValue(playWithOneRound());
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        await pickCard('(em) Ein verzauberter Abend');
        await propose('Anna Berg', '5');
        await propose('Tom', '4');
        await propose('Bernd Koch', '1');
        // Three players may lay three Princes aside, so 11 is the lowest sum, and 10 is refused.
        expect(screen.getByText('Summe 10 — erlaubt 11…14')).toBeInTheDocument();
        expect(saveButton()).toBeDisabled();

        await propose('Bernd Koch', '2');
        expect(screen.getByText('Summe 11 — erlaubt 11…14')).toBeInTheDocument();
        expect(saveButton()).toBeEnabled();
        await userEvent.click(saveButton());

        await waitFor(() =>
            expect(plays.recordRound).toHaveBeenCalledWith('freitagsrunde', 'play-2', {
                card: 'SUM_ENCHANTED_EVENING',
                beschiss: false,
                seats: [
                    { participant: annaSeat, proposals: 5, princess: 'CINDERELLA' },
                    { participant: tomSeat, proposals: 4, princess: null },
                    { participant: berndSeat, proposals: 2, princess: 'SNOW_WHITE' },
                ],
            }),
        );
    });

    it('clears a seat’s Princess from the seat menu', async () => {
        plays.recordRound.mockResolvedValue(playWithOneRound());
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        await userEvent.click(screen.getByRole('button', { name: 'Aktionen für Platz 3' }));
        await userEvent.click(screen.getByRole('menuitem', { name: 'Prinzessin ändern …' }));
        const dialog = await screen.findByRole('dialog', { name: 'Prinzessin von Bernd Koch' });
        await userEvent.click(within(dialog).getByRole('button', { name: 'Keine Prinzessin' }));
        await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

        // Tom carried none either, so both seats now say so.
        expect(screen.getAllByText('Keine Prinzessin')).toHaveLength(2);
        expect(screen.queryByText('Schneewittchen')).not.toBeInTheDocument();

        await pickCard('(c) Maskenball');
        await propose('Anna Berg', '5');
        await propose('Tom', '5');
        await propose('Bernd Koch', '4');
        await userEvent.click(saveButton());

        await waitFor(() =>
            expect(plays.recordRound).toHaveBeenCalledWith('freitagsrunde', 'play-2', {
                card: 'MASQUERADE_BALL',
                beschiss: false,
                seats: [
                    { participant: annaSeat, proposals: 5, princess: 'CINDERELLA' },
                    { participant: tomSeat, proposals: 5, princess: null },
                    { participant: berndSeat, proposals: 4, princess: null },
                ],
            }),
        );
    });

    it('corrects a stored Round from its correction route and returns to the progress', async () => {
        plays.correctRound.mockResolvedValue(playWithOneRound());
        const router = renderApp('/c/freitagsrunde/rebel-princess/play-2/round/1').router;

        await screen.findByRole('heading', { name: 'Runde 1 bearbeiten' });
        expect(screen.getByRole('combobox', { name: 'Rundenkarte' })).toHaveTextContent(
            '(c) Maskenball',
        );
        expect(screen.getByLabelText('Anträge von Anna Berg')).toHaveValue(5);
        expect(screen.getByLabelText('Anträge von Tom')).toHaveValue(6);
        expect(screen.getByLabelText('Anträge von Bernd Koch')).toHaveValue(4);
        expect(screen.getByText('Aschenputtel')).toBeInTheDocument();

        await propose('Tom', '5');
        await userEvent.click(screen.getByRole('button', { name: 'Änderungen speichern' }));

        await waitFor(() =>
            expect(plays.correctRound).toHaveBeenCalledWith('freitagsrunde', 'play-2', 1, {
                card: 'MASQUERADE_BALL',
                beschiss: false,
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

    it('lets the table add a seat and seat a newcomer in the next Round', async () => {
        players.list.mockResolvedValue([
            { id: 'p-1', name: 'Anna Berg' },
            { id: 'p-2', name: 'Bernd Koch' },
            { id: 'p-3', name: 'Carla Ruiz' },
        ]);
        plays.recordRound.mockResolvedValue(playWithOneRound());
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        await userEvent.click(screen.getByRole('button', { name: 'Platz hinzufügen' }));
        await userEvent.click(screen.getByRole('button', { name: 'Spieler wählen' }));
        const dialog = await screen.findByRole('dialog');
        await userEvent.click(within(dialog).getByRole('button', { name: 'Carla Ruiz' }));
        await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

        await pickCard('(c) Maskenball');
        await propose('Anna Berg', '5');
        await propose('Tom', '5');
        await propose('Bernd Koch', '4');
        await propose('Carla Ruiz', '1');
        await userEvent.click(saveButton());

        await waitFor(() =>
            expect(plays.recordRound).toHaveBeenCalledWith('freitagsrunde', 'play-2', {
                card: 'MASQUERADE_BALL',
                beschiss: false,
                seats: [
                    { participant: annaSeat, proposals: 5, princess: 'CINDERELLA' },
                    { participant: tomSeat, proposals: 5, princess: null },
                    { participant: berndSeat, proposals: 4, princess: 'SNOW_WHITE' },
                    {
                        participant: { kind: 'player', playerId: 'p-3', name: 'Carla Ruiz' },
                        proposals: 1,
                        princess: null,
                    },
                ],
            }),
        );
    });

    it('swaps a seat and carries the new occupant’s Princess, not the old one’s', async () => {
        players.list.mockResolvedValue([
            { id: 'p-1', name: 'Anna Berg' },
            { id: 'p-2', name: 'Bernd Koch' },
            { id: 'p-3', name: 'Carla Ruiz' },
        ]);
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        await userEvent.click(screen.getByRole('button', { name: 'Anna Berg' }));
        let dialog = await screen.findByRole('dialog');
        await userEvent.click(within(dialog).getByRole('button', { name: 'Platz leeren' }));
        await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
        await userEvent.click(screen.getByRole('button', { name: 'Spieler wählen' }));
        dialog = await screen.findByRole('dialog');
        await userEvent.click(within(dialog).getByRole('button', { name: 'Carla Ruiz' }));
        await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

        // Anna carried Cinderella; Carla never had a Princess, so only Tom and she carry none.
        expect(screen.queryByText('Aschenputtel')).not.toBeInTheDocument();
        expect(screen.getAllByText('Keine Prinzessin')).toHaveLength(2);
    });

    it('keeps what was typed as a draft, so a reload restores it', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        await pickCard('(c) Maskenball');
        await propose('Anna Berg', '5');

        await waitFor(() =>
            expect(
                readRoundDraft(rebelPrincessRoundDraftKey('freitagsrunde', 'play-2')),
            ).toMatchObject({
                card: 'MASQUERADE_BALL',
                seats: [{ proposals: '5' }, { proposals: '' }, { proposals: '' }],
            }),
        );
    });

    it('drops a middle seat from the line-up and records the Round without it', async () => {
        plays.get.mockResolvedValue(playWithFourSeats());
        plays.recordRound.mockResolvedValue(playWithFourSeats());
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        await userEvent.click(screen.getByRole('button', { name: 'Aktionen für Platz 3' }));
        await userEvent.click(screen.getByRole('menuitem', { name: 'Platz entfernen' }));

        expect(screen.queryByLabelText('Anträge von Tom')).not.toBeInTheDocument();
        // The seats behind Tom close up with their own Princess: Anna keeps Cinderella, the others none.
        expect(screen.getByText('Aschenputtel')).toBeInTheDocument();
        expect(screen.getAllByText('Keine Prinzessin')).toHaveLength(2);
        // Three seats are the fewest a Round has, so no seat can go now.
        await userEvent.click(screen.getByRole('button', { name: 'Aktionen für Platz 1' }));
        expect(screen.getByRole('menuitem', { name: 'Platz entfernen' })).toBeDisabled();

        await pickCard('(c) Maskenball');
        await propose('Anna Berg', '5');
        await propose('Bernd Koch', '5');
        await propose('Carla Ruiz', '4');
        await userEvent.click(saveButton());

        await waitFor(() =>
            expect(plays.recordRound).toHaveBeenCalledWith('freitagsrunde', 'play-2', {
                card: 'MASQUERADE_BALL',
                beschiss: false,
                seats: [
                    { participant: annaSeat, proposals: 5, princess: 'CINDERELLA' },
                    { participant: berndSeat, proposals: 5, princess: null },
                    { participant: carlaSeat, proposals: 4, princess: null },
                ],
            }),
        );
    });

    it('shows the picked Round Card’s rule behind its Details button', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        // No card, no rule.
        expect(
            screen.queryByRole('button', { name: 'Regel der Rundenkarte' }),
        ).not.toBeInTheDocument();

        await pickCard('(c) Maskenball');
        const details = screen.getByRole('button', { name: 'Regel der Rundenkarte' });
        expect(details).toHaveAttribute('aria-expanded', 'false');
        expect(screen.queryByText(/dreht ihr sie um/)).not.toBeInTheDocument();

        await userEvent.click(details);
        expect(details).toHaveAttribute('aria-expanded', 'true');
        expect(screen.getByText(/dreht ihr sie um/)).toBeInTheDocument();

        await userEvent.click(details);
        expect(screen.queryByText(/dreht ihr sie um/)).not.toBeInTheDocument();
    });

    it('keeps the paragraphs a printed rule has', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round');

        await screen.findByRole('heading', { name: 'Runde 2' });
        await pickCard('(ei) Hochzeitsüberraschung');
        await userEvent.click(screen.getByRole('button', { name: 'Regel der Rundenkarte' }));

        // The card prints two paragraphs; the second one starts at Mulan.
        expect(screen.getByText(/^Mulan und die jüngere Stiefschwester/).tagName).toBe('P');
    });

    it('offers no Round Card rule in a language the rules are not written in yet', async () => {
        renderApp('/c/freitagsrunde/rebel-princess/play-2/round', { initialLocale: 'en' });

        await screen.findByRole('heading', { name: 'Round 2' });
        await pickCard('(c) Masquerade Ball', 'Round Card');

        // The card is picked, but its rule is German only for now, so nothing is offered.
        expect(screen.queryByRole('button', { name: 'Round Card rule' })).not.toBeInTheDocument();
    });
});
