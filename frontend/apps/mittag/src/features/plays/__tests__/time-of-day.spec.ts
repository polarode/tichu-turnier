import { describe, expect, it } from 'vitest';

import { timeOfDay } from '@/features/plays/time-of-day.ts';

describe('timeOfDay', () => {
    it('shows the local time of day in the short style of the app language', () => {
        const startedAt = new Date(2026, 10, 30, 12, 41);

        expect(timeOfDay(startedAt, 'de')).toBe('12:41');
        expect(timeOfDay(startedAt, 'en')).toBe('12:41');
    });
});
