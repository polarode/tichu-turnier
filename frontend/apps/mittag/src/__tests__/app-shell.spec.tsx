import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import { renderApp } from '@/test-helpers/render-app.tsx';

vi.mock(
    '@/auth-api/auth.repository.ts',
    () => import('@/test-helpers/signed-out-auth-repository.ts'),
);

describe('AppShell', () => {
    it('shows the German title by default and switches to English through the language switcher', async () => {
        renderApp('/');

        expect(await screen.findByText('Kartenrunde')).toBeInTheDocument();
        expect(document.title).toBe('Kartenrunde');

        await userEvent.click(screen.getByRole('button', { name: 'Sprache' }));
        await userEvent.click(screen.getByRole('menuitemradio', { name: 'Englisch' }));

        expect(await screen.findByText('Card Crew')).toBeInTheDocument();
        expect(document.documentElement.lang).toBe('en');
        expect(document.title).toBe('Card Crew');
    });
});
