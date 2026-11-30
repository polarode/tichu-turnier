import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { Badge } from '../badge.tsx';

describe('Badge', () => {
    it('renders its children with the default size', () => {
        render(<Badge>Doppelsieg</Badge>);
        expect(screen.getByText('Doppelsieg')).toHaveClass('px-2.5', 'text-xs');
    });

    it('takes a compact size for chips that sit beside a line of text', () => {
        render(<Badge size="sm">T✓</Badge>);
        expect(screen.getByText('T✓')).toHaveClass('px-2', 'text-[11px]');
        expect(screen.getByText('T✓')).not.toHaveClass('px-2.5');
    });

    it('applies the soft success and destructive colours of a call made or failed', () => {
        const { rerender } = render(<Badge variant="success">made</Badge>);
        expect(screen.getByText('made')).toHaveClass('bg-success-soft', 'text-success');

        rerender(<Badge variant="destructive">failed</Badge>);
        expect(screen.getByText('failed')).toHaveClass('bg-destructive/10', 'text-destructive');
    });
});
