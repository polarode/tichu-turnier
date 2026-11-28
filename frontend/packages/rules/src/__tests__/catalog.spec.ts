import { describe, expect, it } from 'vitest';

import { rulesDe } from '@tichu/rules/catalogs/de.ts';
import { rulesEn } from '@tichu/rules/catalogs/en.ts';

/**
 * Catalog-coverage check for the rules package. The package's keys are spread
 * into turnier's catalogs, so a key missing from one language or left empty
 * fails here, and every key must sit under the `tichu.` prefix.
 */
describe('rules catalogs', () => {
    it('cover exactly the same set of keys', () => {
        expect(Object.keys(rulesDe).sort()).toEqual(Object.keys(rulesEn).sort());
    });

    it('prefix every key with tichu.', () => {
        for (const key of Object.keys(rulesEn)) {
            expect(key.startsWith('tichu.'), `en:${key}`).toBe(true);
        }
        for (const key of Object.keys(rulesDe)) {
            expect(key.startsWith('tichu.'), `de:${key}`).toBe(true);
        }
    });

    it('translate every key to a non-empty string in both languages', () => {
        for (const [key, value] of Object.entries(rulesEn)) {
            expect(value.trim(), `en:${key}`).not.toBe('');
        }
        for (const [key, value] of Object.entries(rulesDe)) {
            expect(value.trim(), `de:${key}`).not.toBe('');
        }
    });
});
