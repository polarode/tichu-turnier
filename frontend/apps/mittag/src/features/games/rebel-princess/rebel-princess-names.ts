import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';
import type { Princess } from '@/vocabulary/princess.enum.ts';
import type { RoundCard } from '@/vocabulary/round-card.enum.ts';

/**
 * Maps every Rebel Princess Round Card to the catalog key of its name. The record is
 * exhaustive over {@link RoundCard}, so a new card without a name is a compile error.
 */
export const ROUND_CARD_NAMES: Record<RoundCard, TranslationKey> = {
    ONCE_UPON_A_TIME: 'rebelPrincess.roundCard.ONCE_UPON_A_TIME',
    INVITATION: 'rebelPrincess.roundCard.INVITATION',
    MASQUERADE_BALL: 'rebelPrincess.roundCard.MASQUERADE_BALL',
    ROYAL_DECREE: 'rebelPrincess.roundCard.ROYAL_DECREE',
    MUSICAL_CHAIRS: 'rebelPrincess.roundCard.MUSICAL_CHAIRS',
    PETS_REVENGE: 'rebelPrincess.roundCard.PETS_REVENGE',
    LATE_TO_THE_BALL: 'rebelPrincess.roundCard.LATE_TO_THE_BALL',
    POISONED_APPLE: 'rebelPrincess.roundCard.POISONED_APPLE',
    CRYSTAL_CLEAR: 'rebelPrincess.roundCard.CRYSTAL_CLEAR',
    UPSIDE_DOWN: 'rebelPrincess.roundCard.UPSIDE_DOWN',
    DANCING_QUEENS: 'rebelPrincess.roundCard.DANCING_QUEENS',
    THE_PRINCE_ALWAYS_RINGS_TWICE: 'rebelPrincess.roundCard.THE_PRINCE_ALWAYS_RINGS_TWICE',
    WEDDING_GIFT: 'rebelPrincess.roundCard.WEDDING_GIFT',
    AFTER_PARTY: 'rebelPrincess.roundCard.AFTER_PARTY',
    BATHROOM_BREAK: 'rebelPrincess.roundCard.BATHROOM_BREAK',
    SINGLE_FAIRY: 'rebelPrincess.roundCard.SINGLE_FAIRY',
    BLIND_MANS_BLUFF: 'rebelPrincess.roundCard.BLIND_MANS_BLUFF',
    MIDNIGHT_MAKEOVER: 'rebelPrincess.roundCard.MIDNIGHT_MAKEOVER',
    PASS_THE_BOUQUET: 'rebelPrincess.roundCard.PASS_THE_BOUQUET',
    HAGGLE_WITH_THE_HAG: 'rebelPrincess.roundCard.HAGGLE_WITH_THE_HAG',
    ODDS_AND_EVENS: 'rebelPrincess.roundCard.ODDS_AND_EVENS',
    THE_SAME_OLD_STORY: 'rebelPrincess.roundCard.THE_SAME_OLD_STORY',
    BEQUEATHED: 'rebelPrincess.roundCard.BEQUEATHED',
    SURPRISE_WEDDING: 'rebelPrincess.roundCard.SURPRISE_WEDDING',
    ITS_2_DRAFTY_IN_HERE: 'rebelPrincess.roundCard.ITS_2_DRAFTY_IN_HERE',
    POISONED_GIFT: 'rebelPrincess.roundCard.POISONED_GIFT',
    SECRET_BID: 'rebelPrincess.roundCard.SECRET_BID',
    SUM_ENCHANTED_EVENING: 'rebelPrincess.roundCard.SUM_ENCHANTED_EVENING',
};

/**
 * Maps every Rebel Princess Princess to the catalog key of her name, article included.
 * The record is exhaustive over {@link Princess}.
 */
export const PRINCESS_NAMES: Record<Princess, TranslationKey> = {
    CINDERELLA: 'rebelPrincess.princess.CINDERELLA',
    SNOW_WHITE: 'rebelPrincess.princess.SNOW_WHITE',
    LITTLE_MERMAID: 'rebelPrincess.princess.LITTLE_MERMAID',
    POCAHONTAS: 'rebelPrincess.princess.POCAHONTAS',
    SLEEPING_BEAUTY: 'rebelPrincess.princess.SLEEPING_BEAUTY',
    ALICE: 'rebelPrincess.princess.ALICE',
    MULAN: 'rebelPrincess.princess.MULAN',
    SCHEHERAZADE: 'rebelPrincess.princess.SCHEHERAZADE',
    PEA_PRINCESS: 'rebelPrincess.princess.PEA_PRINCESS',
    ICE_PRINCESS: 'rebelPrincess.princess.ICE_PRINCESS',
    RED_RIDING_HOOD: 'rebelPrincess.princess.RED_RIDING_HOOD',
    SWAN_MAIDEN: 'rebelPrincess.princess.SWAN_MAIDEN',
    ELDER_STEPSISTER: 'rebelPrincess.princess.ELDER_STEPSISTER',
    YOUNGER_STEPSISTER: 'rebelPrincess.princess.YOUNGER_STEPSISTER',
    EVIL_QUEEN: 'rebelPrincess.princess.EVIL_QUEEN',
    QUEEN_OF_HEARTS: 'rebelPrincess.princess.QUEEN_OF_HEARTS',
    SEA_WITCH: 'rebelPrincess.princess.SEA_WITCH',
    DARK_FAIRY: 'rebelPrincess.princess.DARK_FAIRY',
};

/**
 * The catalog key of a seat's Princess, or of the line said when it carries none, so a screen shows
 * one or the other without repeating the choice.
 */
export function princessLabelKey(princess: Princess | null): TranslationKey {
    return princess === null ? 'rebelPrincess.round.noPrincess' : PRINCESS_NAMES[princess];
}
