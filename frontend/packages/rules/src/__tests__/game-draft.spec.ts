import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { z } from 'zod';

import { clearDraft, readDraft, storeDraft } from '../game-draft.ts';

const KEY = 'tichu.test.draft';

const noteSchema = z.object({
    note: z.string(),
    count: z.number().int(),
});

describe('game draft storage', () => {
    beforeEach(() => {
        window.localStorage.clear();
    });

    afterEach(() => {
        vi.restoreAllMocks();
        window.localStorage.clear();
    });

    it('reads back a stored draft that matches the schema', () => {
        storeDraft(KEY, { note: 'Rot ist vorne', count: 3 });

        expect(readDraft(KEY, noteSchema)).toEqual({ note: 'Rot ist vorne', count: 3 });
    });

    it('reads null when the stored draft fails the schema', () => {
        window.localStorage.setItem(KEY, JSON.stringify({ note: 'Rot ist vorne', count: 'drei' }));

        expect(readDraft(KEY, noteSchema)).toBeNull();
    });

    it('reads null when the stored text is not JSON', () => {
        window.localStorage.setItem(KEY, '{not json');

        expect(readDraft(KEY, noteSchema)).toBeNull();
    });

    it('reads null for a key with nothing stored', () => {
        expect(readDraft(KEY, noteSchema)).toBeNull();
    });

    it('forgets the draft after clearDraft', () => {
        storeDraft(KEY, { note: 'Blau ist hinten', count: 5 });

        clearDraft(KEY);

        expect(readDraft(KEY, noteSchema)).toBeNull();
    });

    it('swallows a storage read that throws and reads null', () => {
        vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
            throw new Error('storage blocked');
        });

        expect(readDraft(KEY, noteSchema)).toBeNull();
    });

    it('swallows a storage write that throws', () => {
        vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
            throw new Error('quota exceeded');
        });

        expect(() => storeDraft(KEY, { note: 'x', count: 1 })).not.toThrow();
    });
});
