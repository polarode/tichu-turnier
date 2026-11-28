import { describe, expect, it } from 'vitest';

import { teamTone } from '../team-tone.ts';

describe('teamTone', () => {
    it('returns the second tone for index 1', () => {
        expect(teamTone(1)).toEqual({
            dot: 'bg-team-2',
            text: 'text-team-2',
            chip: 'bg-team-2-soft text-team-2',
            tile: 'border-team-2/40 bg-team-2-soft/50',
            fill: 'var(--color-team-2)',
        });
    });

    it('falls back to the first tone for an out-of-range index', () => {
        expect(teamTone(7)).toEqual(teamTone(0));
        expect(teamTone(7).dot).toBe('bg-team-1');
    });
});
