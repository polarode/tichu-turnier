import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { z } from 'zod';

import { clearDraft, clearDraftsWithPrefix, readDraft, storeDraft } from '../game-draft.ts';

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

    it('clears every draft under a prefix, leaving the others', () => {
        storeDraft(`${KEY}.1`, { note: 'eins', count: 1 });
        storeDraft(`${KEY}.2`, { note: 'zwei', count: 2 });
        storeDraft('tichu.other.draft', { note: 'anderes', count: 3 });

        clearDraftsWithPrefix(`${KEY}.`);

        expect(readDraft(`${KEY}.1`, noteSchema)).toBeNull();
        expect(readDraft(`${KEY}.2`, noteSchema)).toBeNull();
        expect(readDraft('tichu.other.draft', noteSchema)).toEqual({ note: 'anderes', count: 3 });
    });

    it('swallows a storage removal that throws when clearing a prefix', () => {
        vi.spyOn(Storage.prototype, 'removeItem').mockImplementation(() => {
            throw new Error('storage blocked');
        });

        expect(() => clearDraftsWithPrefix(`${KEY}.`)).not.toThrow();
    });
});
