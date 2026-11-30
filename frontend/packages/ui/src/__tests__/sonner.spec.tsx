import { act, render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { Toaster, toast } from '../sonner.tsx';

describe('Toaster', () => {
    it('shows a toast with the message passed to toast()', async () => {
        render(<Toaster theme="light" />);

        act(() => {
            toast('Spiel gespeichert');
        });

        expect(await screen.findByText('Spiel gespeichert')).toBeInTheDocument();
    });
});
