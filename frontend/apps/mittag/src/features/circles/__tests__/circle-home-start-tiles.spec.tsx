import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthRepository } from '@/auth-api/auth.repository.ts';
import { CirclesRepository } from '@/circles-api/circles.repository.ts';
import { PlayersRepository } from '@/players-api/players.repository.ts';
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

const auth = vi.mocked(AuthRepository);
const circles = vi.mocked(CirclesRepository);
const players = vi.mocked(PlayersRepository);
const plays = vi.mocked(PlaysRepository);

const noSession = () =>
    new ApiError({ code: 'UNAUTHENTICATED', status: 401, field: null, message: 'no session' });

const shared = {
    id: 'c-1',
    slug: 'freitagsrunde',
    name: 'Freitagsrunde',
    access: 'SHARED_LOGIN' as const,
};

describe('Circle home start tiles', () => {
    beforeEach(() => {
        window.localStorage.clear();
        vi.resetAllMocks();
        auth.session.mockRejectedValue(noSession());
        circles.get.mockResolvedValue(shared);
        players.list.mockResolvedValue([]);
        plays.latest.mockResolvedValue(null);
        plays.recent.mockResolvedValue([]);
        plays.running.mockResolvedValue([]);
    });

    it('gives every Game Type a tile with the actions that start it', async () => {
        renderApp('/c/freitagsrunde');

        expect(await screen.findByRole('heading', { name: 'Tichu' })).toBeInTheDocument();
        expect(screen.getByRole('heading', { name: 'Rebel Princess' })).toBeInTheDocument();
        expect(screen.getByRole('link', { name: 'Neues Spiel' })).toHaveAttribute(
            'href',
            '/c/freitagsrunde/tichu/new',
        );
        expect(screen.getByRole('link', { name: 'Neues Match' })).toHaveAttribute(
            'href',
            '/c/freitagsrunde/tichu/match/new',
        );
        expect(screen.getByRole('link', { name: 'Neue Partie' })).toHaveAttribute(
            'href',
            '/c/freitagsrunde/rebel-princess/new',
        );
    });

    it('says what starting each Game Type means, above the Circle history', async () => {
        renderApp('/c/freitagsrunde');

        expect(await screen.findByText('Ein einzelnes Spiel oder ein Match')).toBeInTheDocument();
        expect(screen.getByText('Eine Partie über mehrere Runden')).toBeInTheDocument();
        expect(screen.getByRole('heading', { name: 'Was spielt ihr?' })).toBeInTheDocument();
    });

    it('opens the New Rebel Princess Play screen from its tile', async () => {
        renderApp('/c/freitagsrunde');

        await userEvent.click(await screen.findByRole('link', { name: 'Neue Partie' }));

        expect(
            await screen.findByRole('heading', { name: 'Neue Rebel-Princess-Partie' }),
        ).toBeInTheDocument();
        expect(screen.getByRole('button', { name: 'Partie starten' })).toBeDisabled();
    });
});
