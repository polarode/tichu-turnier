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

/**
 * The Proposal a seat's typed text stands for: a field left blank counts as 0, because a table reads
 * nothing entered as no Proposal. Null while the text is not a whole number.
 */
export function proposalOf(text: string): number | null {
    const trimmed = text.trim();
    if (trimmed === '') return 0;
    return isWholeProposal(trimmed) ? Number(trimmed) : null;
}

/** The sum of the typed Proposals, blank fields counted as 0, or null while any text is not a whole number. */
export function proposalSum(seats: readonly { proposals: string }[]): number | null {
    if (seats.length === 0) return null;
    let sum = 0;
    for (const seat of seats) {
        const proposal = proposalOf(seat.proposals);
        if (proposal === null) return null;
        sum += proposal;
    }
    return sum;
}

/**
 * The draft's shape plus the rules a saved Round obeys: a Round Card, a line-up of 3 to 6 seats that are
 * all taken, a whole Proposal per seat (a blank field counting as 0) and their sum inside the card's
 * range. These mirror what the backend checks, so Save is offered exactly when the Round could be
 * recorded; the screen says what the sum has to be, so the issues carry no message of their own.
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
