import { beforeEach, describe, expect, it } from 'vitest';

import {
    clearRoundDraft,
    clearRoundCorrectionDrafts,
    readRoundDraft,
    rebelPrincessRoundDraftKey,
    rebelPrincessRoundCorrectionDraftKey,
    writeRoundDraft,
    type RoundDraft,
} from '@/features/games/rebel-princess/round-draft.ts';

const anna = { kind: 'player' as const, playerId: 'p-1', name: 'Anna Berg' };
const tom = { kind: 'guest' as const, name: 'Tom' };

const draft: RoundDraft = {
    card: 'MASQUERADE_BALL',
    beschiss: true,
    seats: [
        { participant: anna, proposals: '5', princess: 'CINDERELLA' },
        { participant: tom, proposals: '6', princess: null },
        { participant: null, proposals: '', princess: null },
    ],
};

describe('round draft', () => {
    beforeEach(() => {
        window.localStorage.clear();
    });

    it('reads back what was written', () => {
        const key = rebelPrincessRoundDraftKey('freitagsrunde', 'play-2');
        writeRoundDraft(key, draft);

        expect(readRoundDraft(key)).toEqual(draft);
    });

    it('reads a draft stored before the Beschiss mark as a Round that was not flagged', () => {
        const key = rebelPrincessRoundDraftKey('freitagsrunde', 'play-2');
        window.localStorage.setItem(
            key,
            JSON.stringify({ card: 'MASQUERADE_BALL', seats: draft.seats }),
        );

        expect(readRoundDraft(key)).toEqual({
            card: 'MASQUERADE_BALL',
            beschiss: false,
            seats: draft.seats,
        });
    });

    it('answers null for a stored draft of the older shape with the seats kept apart', () => {
        const key = rebelPrincessRoundDraftKey('freitagsrunde', 'play-2');
        window.localStorage.setItem(
            key,
            JSON.stringify({
                card: 'MASQUERADE_BALL',
                seats: [anna, tom, null],
                proposals: ['5', '6', ''],
                princesses: ['CINDERELLA', null, null],
            }),
        );

        expect(readRoundDraft(key)).toBeNull();
    });

    it('answers null for a stored draft without seats', () => {
        const key = rebelPrincessRoundDraftKey('freitagsrunde', 'play-2');
        window.localStorage.setItem(
            key,
            JSON.stringify({ card: 'MASQUERADE_BALL', proposals: ['5'], princesses: [null] }),
        );

        expect(readRoundDraft(key)).toBeNull();
    });

    it('clearRoundDraft removes only the given key', () => {
        const nextKey = rebelPrincessRoundDraftKey('freitagsrunde', 'play-2');
        const correctionKey = rebelPrincessRoundCorrectionDraftKey('freitagsrunde', 'play-2', 1);
        writeRoundDraft(nextKey, draft);
        writeRoundDraft(correctionKey, draft);

        clearRoundDraft(nextKey);

        expect(readRoundDraft(nextKey)).toBeNull();
        expect(readRoundDraft(correctionKey)).toEqual(draft);
    });

    it('clearRoundCorrectionDrafts removes every Round correction of the Play, but not the next Round’s draft', () => {
        const nextKey = rebelPrincessRoundDraftKey('freitagsrunde', 'play-2');
        const correction1 = rebelPrincessRoundCorrectionDraftKey('freitagsrunde', 'play-2', 1);
        const correction2 = rebelPrincessRoundCorrectionDraftKey('freitagsrunde', 'play-2', 2);
        const otherPlay = rebelPrincessRoundCorrectionDraftKey('freitagsrunde', 'play-9', 1);
        writeRoundDraft(nextKey, draft);
        writeRoundDraft(correction1, draft);
        writeRoundDraft(correction2, draft);
        writeRoundDraft(otherPlay, draft);

        clearRoundCorrectionDrafts('freitagsrunde', 'play-2');

        expect(readRoundDraft(correction1)).toBeNull();
        expect(readRoundDraft(correction2)).toBeNull();
        expect(readRoundDraft(nextKey)).toEqual(draft);
        expect(readRoundDraft(otherPlay)).toEqual(draft);
    });
});
