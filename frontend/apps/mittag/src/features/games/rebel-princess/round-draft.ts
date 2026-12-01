import { clearDraft, readDraft, storeDraft } from '@tichu/rules/game-draft.ts';
import { z } from 'zod';

import { PRINCESSES } from '@/vocabulary/princess.enum.ts';
import { ROUND_CARDS } from '@/vocabulary/round-card.enum.ts';

/**
 * The unsaved Round of one Play: the Round Card, the Proposals as typed (one text per seat) and the
 * Princess of each seat. Kept per Play so a reload restores it.
 */
const roundDraftSchema = z.object({
    card: z.enum(ROUND_CARDS).nullable(),
    proposals: z.string().array(),
    princesses: z.enum(PRINCESSES).nullable().array(),
});

export type RoundDraft = z.infer<typeof roundDraftSchema>;

/** localStorage key of the unsaved Round of one Rebel Princess Play. */
export function rebelPrincessRoundDraftKey(slug: string, playId: string): string {
    return `mittag.rebelPrincess.round.${slug}.${playId}`;
}

/** The stored draft when it fits the Play's seat count; null otherwise, so a stale draft is ignored. */
export function readRoundDraft(key: string, seatCount: number): RoundDraft | null {
    const draft = readDraft(key, roundDraftSchema);
    if (draft === null) return null;
    return draft.proposals.length === seatCount && draft.princesses.length === seatCount
        ? draft
        : null;
}

export function writeRoundDraft(key: string, draft: RoundDraft): void {
    storeDraft<RoundDraft>(key, draft);
}

export function clearRoundDraft(key: string): void {
    clearDraft(key);
}
