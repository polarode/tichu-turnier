import { describe, expect, it } from 'vitest';

import { roundCardRuleText } from '@/features/games/rebel-princess/round-card-rule-texts.ts';
import { ROUND_CARDS, RoundCard } from '@/vocabulary/round-card.enum.ts';

describe('Rebel Princess Round Card details', () => {
    it('reads the rule of a card in German', () => {
        expect(roundCardRuleText(RoundCard.MASQUERADE_BALL, 'de')).toContain(
            'Nachdem alle ihre Karten gespielt haben, dreht ihr sie um',
        );
    });

    it('has a rule for every card in German', () => {
        for (const card of ROUND_CARDS) {
            expect(roundCardRuleText(card, 'de'), card).toBeTruthy();
        }
    });

    it('says nothing in a language the rules are not written in yet', () => {
        expect(roundCardRuleText(RoundCard.MASQUERADE_BALL, 'en')).toBeNull();
    });

    it('says nothing while no card is picked', () => {
        expect(roundCardRuleText(null, 'de')).toBeNull();
    });
});
