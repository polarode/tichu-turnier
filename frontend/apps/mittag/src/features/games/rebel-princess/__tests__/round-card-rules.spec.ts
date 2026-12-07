import { describe, expect, it } from 'vitest';

import { proposalRange } from '@/features/games/rebel-princess/round-card-rules.ts';
import { RoundCard } from '@/vocabulary/round-card.enum.ts';

/**
 * The Proposal total a Round Card allows. The expected values are hand-worked from the Rebel
 * Princess rules (cards per suit 9 / 10 / 10 / 12 for 3 / 4 / 5 / 6 players) and copied from the
 * backend's RoundCardTest, not recomputed from the code.
 */
describe('proposalRange', () => {
    it('allows exactly cards per suit plus five for a plain card', () => {
        expect(proposalRange(RoundCard.MASQUERADE_BALL, 3)).toEqual({ min: 14, max: 14 });
        expect(proposalRange(RoundCard.MASQUERADE_BALL, 4)).toEqual({ min: 15, max: 15 });
        expect(proposalRange(RoundCard.MASQUERADE_BALL, 5)).toEqual({ min: 15, max: 15 });
        expect(proposalRange(RoundCard.MASQUERADE_BALL, 6)).toEqual({ min: 17, max: 17 });
    });

    it('allows exactly two cards per suit plus five for Pets Revenge', () => {
        expect(proposalRange(RoundCard.PETS_REVENGE, 3)).toEqual({ min: 23, max: 23 });
        expect(proposalRange(RoundCard.PETS_REVENGE, 4)).toEqual({ min: 25, max: 25 });
        expect(proposalRange(RoundCard.PETS_REVENGE, 5)).toEqual({ min: 25, max: 25 });
        expect(proposalRange(RoundCard.PETS_REVENGE, 6)).toEqual({ min: 29, max: 29 });
    });

    it('allows from cards per suit plus five up to three cards per suit plus five for Dancing Queens', () => {
        expect(proposalRange(RoundCard.DANCING_QUEENS, 3)).toEqual({ min: 14, max: 32 });
        expect(proposalRange(RoundCard.DANCING_QUEENS, 4)).toEqual({ min: 15, max: 35 });
        expect(proposalRange(RoundCard.DANCING_QUEENS, 5)).toEqual({ min: 15, max: 35 });
        expect(proposalRange(RoundCard.DANCING_QUEENS, 6)).toEqual({ min: 17, max: 41 });
    });

    it('allows from cards per suit plus five up to two cards per suit plus five for Bathroom Break', () => {
        expect(proposalRange(RoundCard.BATHROOM_BREAK, 3)).toEqual({ min: 14, max: 23 });
        expect(proposalRange(RoundCard.BATHROOM_BREAK, 4)).toEqual({ min: 15, max: 25 });
        expect(proposalRange(RoundCard.BATHROOM_BREAK, 5)).toEqual({ min: 15, max: 25 });
        expect(proposalRange(RoundCard.BATHROOM_BREAK, 6)).toEqual({ min: 17, max: 29 });
    });

    it('allows exactly five for Single Fairy at every player count', () => {
        expect(proposalRange(RoundCard.SINGLE_FAIRY, 3)).toEqual({ min: 5, max: 5 });
        expect(proposalRange(RoundCard.SINGLE_FAIRY, 4)).toEqual({ min: 5, max: 5 });
        expect(proposalRange(RoundCard.SINGLE_FAIRY, 5)).toEqual({ min: 5, max: 5 });
        expect(proposalRange(RoundCard.SINGLE_FAIRY, 6)).toEqual({ min: 5, max: 5 });
    });

    it('allows exactly five minus cards per suit for The Same Old Story', () => {
        expect(proposalRange(RoundCard.THE_SAME_OLD_STORY, 3)).toEqual({ min: -4, max: -4 });
        expect(proposalRange(RoundCard.THE_SAME_OLD_STORY, 4)).toEqual({ min: -5, max: -5 });
        expect(proposalRange(RoundCard.THE_SAME_OLD_STORY, 5)).toEqual({ min: -5, max: -5 });
        expect(proposalRange(RoundCard.THE_SAME_OLD_STORY, 6)).toEqual({ min: -7, max: -7 });
    });

    it('allows from minus tricks per player up to cards per suit plus five for Secret Bid', () => {
        expect(proposalRange(RoundCard.SECRET_BID, 3)).toEqual({ min: -12, max: 14 });
        expect(proposalRange(RoundCard.SECRET_BID, 4)).toEqual({ min: -10, max: 15 });
        expect(proposalRange(RoundCard.SECRET_BID, 5)).toEqual({ min: -8, max: 15 });
        expect(proposalRange(RoundCard.SECRET_BID, 6)).toEqual({ min: -8, max: 17 });
    });

    it('allows the usual total down to one Prince fewer per player for Sum Enchanted Evening', () => {
        expect(proposalRange(RoundCard.SUM_ENCHANTED_EVENING, 3)).toEqual({ min: 11, max: 14 });
        expect(proposalRange(RoundCard.SUM_ENCHANTED_EVENING, 4)).toEqual({ min: 11, max: 15 });
        expect(proposalRange(RoundCard.SUM_ENCHANTED_EVENING, 5)).toEqual({ min: 10, max: 15 });
        expect(proposalRange(RoundCard.SUM_ENCHANTED_EVENING, 6)).toEqual({ min: 11, max: 17 });
    });

    it('answers null outside three to six players', () => {
        expect(proposalRange(RoundCard.MASQUERADE_BALL, 2)).toBeNull();
        expect(proposalRange(RoundCard.MASQUERADE_BALL, 7)).toBeNull();
    });
});
