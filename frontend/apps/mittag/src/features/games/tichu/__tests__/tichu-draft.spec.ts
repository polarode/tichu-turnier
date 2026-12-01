import { emptyFormState } from '@tichu/rules/game-form.model.ts';
import { beforeEach, describe, expect, it } from 'vitest';

import {
    clearTichuDraft,
    readTichuDraft,
    tichuDraftKey,
    tichuMatchDraftKey,
    writeTichuSeats,
    writeTichuValues,
} from '@/features/games/tichu/tichu-draft.ts';

const circleSeats = [
    { kind: 'player', playerId: 'p-1' },
    { kind: 'player', playerId: 'p-2' },
    null,
    null,
] as const;

const matchSeats = [
    { kind: 'player', playerId: 'p-3' },
    { kind: 'guest', name: 'Tom' },
    { kind: 'player', playerId: 'p-4' },
    null,
] as const;

describe('Tichu draft keys', () => {
    beforeEach(() => {
        window.localStorage.clear();
    });

    it('keeps a Match draft and the Circle draft apart', () => {
        writeTichuSeats(tichuDraftKey('freitagsrunde'), [...circleSeats]);
        writeTichuSeats(tichuMatchDraftKey('freitagsrunde', 'match-1'), [...matchSeats]);

        expect(readTichuDraft(tichuDraftKey('freitagsrunde'))?.seats).toEqual(circleSeats);
        expect(readTichuDraft(tichuMatchDraftKey('freitagsrunde', 'match-1'))?.seats).toEqual(
            matchSeats,
        );
    });

    it('clears a Match draft without touching the Circle draft', () => {
        writeTichuSeats(tichuDraftKey('freitagsrunde'), [...circleSeats]);
        writeTichuSeats(tichuMatchDraftKey('freitagsrunde', 'match-1'), [...matchSeats]);
        writeTichuValues(tichuMatchDraftKey('freitagsrunde', 'match-1'), emptyFormState());

        clearTichuDraft(tichuMatchDraftKey('freitagsrunde', 'match-1'));

        expect(readTichuDraft(tichuMatchDraftKey('freitagsrunde', 'match-1'))).toBeNull();
        expect(readTichuDraft(tichuDraftKey('freitagsrunde'))?.seats).toEqual(circleSeats);
    });
});
