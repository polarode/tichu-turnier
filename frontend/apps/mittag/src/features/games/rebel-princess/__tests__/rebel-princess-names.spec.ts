import { describe, expect, it } from 'vitest';

import {
    princessLabelKey,
    roundCardLabel,
    roundCardNameKey,
} from '@/features/games/rebel-princess/rebel-princess-names.ts';
import { de } from '@/shared/i18n/catalogs/de.ts';
import { en, type TranslationKey } from '@/shared/i18n/catalogs/en.ts';
import { PRINCESSES } from '@/vocabulary/princess.enum.ts';
import { ROUND_CARDS } from '@/vocabulary/round-card.enum.ts';

describe('Rebel Princess vocabulary', () => {
    it('lists the 28 Round Cards under their stored keys', () => {
        expect([...ROUND_CARDS]).toEqual([
            'ONCE_UPON_A_TIME',
            'INVITATION',
            'MASQUERADE_BALL',
            'ROYAL_DECREE',
            'MUSICAL_CHAIRS',
            'PETS_REVENGE',
            'LATE_TO_THE_BALL',
            'POISONED_APPLE',
            'CRYSTAL_CLEAR',
            'UPSIDE_DOWN',
            'DANCING_QUEENS',
            'THE_PRINCE_ALWAYS_RINGS_TWICE',
            'WEDDING_GIFT',
            'AFTER_PARTY',
            'BATHROOM_BREAK',
            'SINGLE_FAIRY',
            'BLIND_MANS_BLUFF',
            'MIDNIGHT_MAKEOVER',
            'PASS_THE_BOUQUET',
            'HAGGLE_WITH_THE_HAG',
            'ODDS_AND_EVENS',
            'THE_SAME_OLD_STORY',
            'BEQUEATHED',
            'SURPRISE_WEDDING',
            'ITS_2_DRAFTY_IN_HERE',
            'POISONED_GIFT',
            'SECRET_BID',
            'SUM_ENCHANTED_EVENING',
        ]);
    });

    it('lists the 18 Princesses under their stored keys', () => {
        expect([...PRINCESSES]).toEqual([
            'CINDERELLA',
            'SNOW_WHITE',
            'LITTLE_MERMAID',
            'POCAHONTAS',
            'SLEEPING_BEAUTY',
            'ALICE',
            'MULAN',
            'SCHEHERAZADE',
            'PEA_PRINCESS',
            'ICE_PRINCESS',
            'RED_RIDING_HOOD',
            'SWAN_MAIDEN',
            'ELDER_STEPSISTER',
            'YOUNGER_STEPSISTER',
            'EVIL_QUEEN',
            'QUEEN_OF_HEARTS',
            'SEA_WITCH',
            'DARK_FAIRY',
        ]);
    });
});

describe('Rebel Princess names', () => {
    /** The German catalog, as the screens read names through `t`. */
    const german = (key: TranslationKey) => de[key];

    it('gives every Round Card a non-empty name in both catalogs', () => {
        for (const card of ROUND_CARDS) {
            const key = roundCardNameKey(card);
            expect(en[key], `en:${key}`).toBeTruthy();
            expect(de[key], `de:${key}`).toBeTruthy();
        }
    });

    it('gives every Princess a non-empty name in both catalogs', () => {
        for (const princess of PRINCESSES) {
            const key = princessLabelKey(princess);
            expect(en[key], `en:${key}`).toBeTruthy();
            expect(de[key], `de:${key}`).toBeTruthy();
        }
    });

    it('spells the Round Card names as printed', () => {
        expect(de[roundCardNameKey('MASQUERADE_BALL')]).toBe('Maskenball');
        expect(en[roundCardNameKey('MASQUERADE_BALL')]).toBe('Masquerade Ball');
        expect(de[roundCardNameKey('THE_SAME_OLD_STORY')]).toBe('Die alte Leier');
        expect(en[roundCardNameKey('THE_SAME_OLD_STORY')]).toBe('The Same Old Story');
    });

    it('gives every Round Card the letter printed on its 2nd-edition card', () => {
        for (const card of ROUND_CARDS) {
            expect(roundCardLabel(card, german), card).toMatch(/^\(([a-u]|e[g-m])\) /);
        }
        // The 21 base cards run a–u, the expansion's seven continue as eg–em.
        expect(roundCardLabel('ONCE_UPON_A_TIME', german)).toBe('(a) Es war einmal …');
        expect(roundCardLabel('MASQUERADE_BALL', german)).toBe('(c) Maskenball');
        expect(roundCardLabel('ODDS_AND_EVENS', german)).toBe('(u) Gerade und ungerade');
        expect(roundCardLabel('THE_SAME_OLD_STORY', german)).toBe('(eg) Die alte Leier');
        expect(roundCardLabel('SUM_ENCHANTED_EVENING', german)).toBe('(em) Ein verzauberter Abend');
    });

    it('names a Round Card as its printed card does, in the reader’s language', () => {
        expect(roundCardLabel('MASQUERADE_BALL', german)).toBe('(c) Maskenball');
        expect(roundCardLabel('MASQUERADE_BALL', (key) => en[key])).toBe('(c) Masquerade Ball');
    });

    it('names a seat’s Princess, or says when it carries none', () => {
        expect(princessLabelKey('QUEEN_OF_HEARTS')).toBe('rebelPrincess.princess.QUEEN_OF_HEARTS');
        expect(princessLabelKey(null)).toBe('rebelPrincess.round.noPrincess');
    });

    it('spells the Princess names with their articles as printed', () => {
        expect(de[princessLabelKey('LITTLE_MERMAID')]).toBe('Die kleine Meerjungfrau');
        expect(en[princessLabelKey('LITTLE_MERMAID')]).toBe('The Little Mermaid');
        expect(de[princessLabelKey('QUEEN_OF_HEARTS')]).toBe('Die Herzkönigin');
        expect(en[princessLabelKey('QUEEN_OF_HEARTS')]).toBe('The Queen of Hearts');
    });
});
