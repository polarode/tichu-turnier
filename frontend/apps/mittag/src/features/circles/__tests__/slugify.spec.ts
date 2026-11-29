import { describe, expect, it } from 'vitest';

import { slugify } from '@/features/circles/slugify.ts';

describe('slugify', () => {
    it('lowercases a plain name and joins its words with a dash', () => {
        expect(slugify('Mittag Runde')).toBe('mittag-runde');
    });

    it('transliterates German umlauts and sharp s before stripping the rest', () => {
        expect(slugify('Bürö  Crew!')).toBe('bueroe-crew');
        expect(slugify('Ärger & Öl & Groß')).toBe('aerger-oel-gross');
    });

    it('strips other diacritics and collapses any run of separators into one dash', () => {
        expect(slugify('  --Ça va--  ')).toBe('ca-va');
    });

    it('cuts to 40 characters without leaving a trailing dash', () => {
        expect(slugify('a'.repeat(39) + ' b')).toBe('a'.repeat(39));
        expect(slugify('a'.repeat(45))).toBe('a'.repeat(40));
    });

    it('gives an empty slug when nothing usable is left', () => {
        expect(slugify('  !!! ')).toBe('');
    });
});
