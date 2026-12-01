import { describe, expect, it } from 'vitest';

import { isRematchOpen } from '@/features/games/tichu/rematch.ts';

describe('isRematchOpen', () => {
    const now = new Date('2026-11-30T20:00:00Z');

    it('keeps the Rematch open for a latest Play last active exactly two hours ago', () => {
        expect(isRematchOpen(new Date('2026-11-30T18:00:00Z'), now)).toBe(true);
    });

    it('closes the Rematch one millisecond after two hours of last activity', () => {
        expect(isRematchOpen(new Date('2026-11-30T17:59:59.999Z'), now)).toBe(false);
    });
});
