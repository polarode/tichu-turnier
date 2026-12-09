import {
    clearDraft,
    clearDraftsWithPrefix,
    readDraft,
    storeDraft,
} from '@tichu/rules/game-draft.ts';
import { z } from 'zod';

import { PRINCESSES } from '@/vocabulary/princess.enum.ts';
import { ROUND_CARDS } from '@/vocabulary/round-card.enum.ts';

/** One seat of the unsaved line-up as stored in the draft: a Player with id and name, or a Guest with its name. */
const participantDraftSchema = z.discriminatedUnion('kind', [
    z.object({ kind: z.literal('player'), playerId: z.string(), name: z.string() }),
    z.object({ kind: z.literal('guest'), name: z.string() }),
]);

/** One seat of the unsaved Round: who sits there (null while empty), its Proposals as typed and its Princess. */
const roundDraftSeatSchema = z.object({
    participant: participantDraftSchema.nullable(),
    proposals: z.string(),
    princess: z.enum(PRINCESSES).nullable(),
});

/**
 * The unsaved Round of one Play: the Round Card, whether it is a Beschiss and its seats in seat order,
 * each with the participant who sits there, the Proposals as typed and the Princess. Kept per Play so a
 * reload restores it.
 */
export const roundDraftSchema = z.object({
    card: z.enum(ROUND_CARDS).nullable(),
    // A draft stored before the flag existed reads as a Round that was not flagged, so it keeps what was typed.
    beschiss: z.boolean().catch(false),
    seats: roundDraftSeatSchema.array(),
});

export type RoundDraft = z.infer<typeof roundDraftSchema>;
export type RoundDraftSeat = z.infer<typeof roundDraftSeatSchema>;

/** localStorage key of the unsaved next Round of one Rebel Princess Play. */
export function rebelPrincessRoundDraftKey(slug: string, playId: string): string {
    return `mittag.rebelPrincess.round.${slug}.${playId}`;
}

/** localStorage key of the unsaved correction of the Round with the given number of one Play. */
export function rebelPrincessRoundCorrectionDraftKey(
    slug: string,
    playId: string,
    number: number,
): string {
    return `mittag.rebelPrincess.round.${slug}.${playId}.${number}`;
}

/** The stored draft of the Round under [key]; null when nothing was stored or the shape no longer fits. */
export function readRoundDraft(key: string): RoundDraft | null {
    return readDraft(key, roundDraftSchema);
}

export function writeRoundDraft(key: string, draft: RoundDraft): void {
    storeDraft<RoundDraft>(key, draft);
}

export function clearRoundDraft(key: string): void {
    clearDraft(key);
}

/**
 * Drops every stored Round correction of the Play. Deleting a Round renumbers the Rounds after it down,
 * so a stored correction would seed the wrong Round; a Play that ends or starts again leaves none
 * behind either.
 */
export function clearRoundCorrectionDrafts(slug: string, playId: string): void {
    clearDraftsWithPrefix(`${rebelPrincessRoundDraftKey(slug, playId)}.`);
}
