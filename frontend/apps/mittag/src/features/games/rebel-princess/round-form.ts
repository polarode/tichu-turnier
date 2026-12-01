import { z } from 'zod';

import { roundDraftSchema } from '@/features/games/rebel-princess/round-draft.ts';
import { proposalRange } from '@/features/games/rebel-princess/round-card-rules.ts';

/** A Round seats 3 to 6 players. */
export const MIN_SEATS = 3;
export const MAX_SEATS = 6;

/** Whole numbers only, negatives included: Proposals may be negative (for example Secret Bid). */
export function isWholeProposal(text: string): boolean {
    return /^-?\d+$/.test(text.trim());
}

/** The sum of the typed Proposals, or null while any seat's text is not a whole number. */
export function proposalSum(seats: readonly { proposals: string }[]): number | null {
    const texts = seats.map((seat) => seat.proposals.trim());
    if (texts.length === 0 || !texts.every(isWholeProposal)) return null;
    return texts.reduce((total, text) => total + Number(text), 0);
}

/**
 * The draft's shape plus the rules a saved Round obeys: a Round Card, a line-up of 3 to 6 seats that are
 * all taken, a whole Proposal per seat and their sum inside the card's range. These mirror what the
 * backend checks, so Save is offered exactly when the Round could be recorded; the screen says what the
 * sum has to be, so the issues carry no message of their own.
 */
export const roundFormSchema = roundDraftSchema.superRefine((draft, ctx) => {
    if (draft.card === null) {
        ctx.addIssue({ code: z.ZodIssueCode.custom, path: ['card'], message: 'card' });
        return;
    }
    if (draft.seats.length < MIN_SEATS || draft.seats.length > MAX_SEATS) {
        ctx.addIssue({ code: z.ZodIssueCode.custom, path: ['seats'], message: 'seatCount' });
        return;
    }
    if (draft.seats.some((seat) => seat.participant === null)) {
        ctx.addIssue({ code: z.ZodIssueCode.custom, path: ['seats'], message: 'seatEmpty' });
        return;
    }
    const sum = proposalSum(draft.seats);
    const range = proposalRange(draft.card, draft.seats.length);
    if (sum === null || range === null || sum < range.min || sum > range.max) {
        ctx.addIssue({ code: z.ZodIssueCode.custom, path: ['seats'], message: 'proposals' });
    }
});
