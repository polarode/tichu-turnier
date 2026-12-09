import { describe, expect, it } from 'vitest';

import { proposalSum, roundFormSchema } from '@/features/games/rebel-princess/round-form.ts';
import type { RoundCard } from '@/vocabulary/round-card.enum.ts';

const anna = { kind: 'player' as const, playerId: 'p-1', name: 'Anna Berg' };

/** A seat that is taken, with the Proposals typed and no Princess. */
const seatOf = (proposals: string) => ({ participant: anna, proposals, princess: null });

/** A draft with one seat per given Proposal text. */
const draftOf = (card: RoundCard | null, proposals: string[]) => ({
    card,
    beschiss: false,
    seats: proposals.map(seatOf),
});

describe('roundFormSchema', () => {
    it('accepts a Round whose Proposals add up to what its card allows', () => {
        // Masquerade Ball asks for exactly 14 with three seats.
        expect(roundFormSchema.safeParse(draftOf('MASQUERADE_BALL', ['5', '5', '4'])).success).toBe(
            true,
        );
    });

    it('refuses a Round without a card', () => {
        expect(roundFormSchema.safeParse(draftOf(null, ['5', '5', '4'])).success).toBe(false);
    });

    it('refuses a Round with an empty seat', () => {
        const draft = draftOf('MASQUERADE_BALL', ['5', '5', '4']);
        draft.seats[1] = { participant: null as never, proposals: '5', princess: null };

        expect(roundFormSchema.safeParse(draft).success).toBe(false);
    });

    it('refuses Proposals that are not whole numbers', () => {
        expect(
            roundFormSchema.safeParse(draftOf('MASQUERADE_BALL', ['5', '5', '4.5'])).success,
        ).toBe(false);
    });

    it('accepts blank Proposals when the card allows the 0 they stand for', () => {
        // Secret Bid with three seats allows -12 to 14, so no Proposal at all is a valid Round.
        expect(roundFormSchema.safeParse(draftOf('SECRET_BID', ['', '', ''])).success).toBe(true);
    });

    it('refuses blank Proposals when the card asks for more than 0', () => {
        expect(roundFormSchema.safeParse(draftOf('MASQUERADE_BALL', ['', '', ''])).success).toBe(
            false,
        );
    });

    it('refuses a sum outside the card’s range', () => {
        expect(roundFormSchema.safeParse(draftOf('MASQUERADE_BALL', ['5', '5', '5'])).success).toBe(
            false,
        );
    });

    it('refuses a line-up outside three to six seats', () => {
        expect(roundFormSchema.safeParse(draftOf('MASQUERADE_BALL', ['7', '7'])).success).toBe(
            false,
        );
        expect(
            roundFormSchema.safeParse(
                draftOf('MASQUERADE_BALL', ['2', '2', '2', '2', '2', '2', '2']),
            ).success,
        ).toBe(false);
    });
});

describe('proposalSum', () => {
    it('adds the typed Proposals', () => {
        expect(proposalSum([seatOf('5'), seatOf(' 6 '), seatOf('4')])).toBe(15);
    });

    it('adds negative Proposals, as Secret Bid asks for', () => {
        expect(proposalSum([seatOf('-3'), seatOf('2'), seatOf('5')])).toBe(4);
    });

    it('counts a blank field as 0, the way a table reads an empty one', () => {
        expect(proposalSum([seatOf(''), seatOf(''), seatOf('')])).toBe(0);
        expect(proposalSum([seatOf('7'), seatOf('7'), seatOf(' ')])).toBe(14);
    });

    it('answers null while a seat’s text is not a whole number', () => {
        expect(proposalSum([seatOf('5'), seatOf('drei')])).toBeNull();
    });

    it('answers null for an empty line-up', () => {
        expect(proposalSum([])).toBeNull();
    });
});
