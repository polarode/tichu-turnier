import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';
import type { Princess } from '@/vocabulary/princess.enum.ts';
import type { RoundCard } from '@/vocabulary/round-card.enum.ts';

/*
 * How the Rebel Princess catalogue is named on screen. A value's catalog key is its own name behind
 * the catalogue's prefix, so nothing here lists the vocabulary a second time: the catalogs name one
 * string per card and per Princess, and a value whose string is missing fails to compile, because the
 * derived key no longer fits `TranslationKey`.
 */

/** Says one catalog string in the reader's language, as `useI18n()`'s `t` does. */
type Translate = (key: TranslationKey) => string;

/** The catalog key of a Round Card's name. */
export function roundCardNameKey(card: RoundCard): TranslationKey {
    return `rebelPrincess.roundCard.${card}`;
}

/**
 * The letter printed in a Round Card's corner by the 2nd edition (`a`–`u`) and its expansion
 * (`eg`–`em`), the letters the old score-tracker entered. It cannot be derived from the key, and it
 * is a hint only: a card is stored and named by its key, because another edition prints different
 * letters on it (ADR 0006).
 */
const ROUND_CARD_LETTERS: Record<RoundCard, string> = {
    ONCE_UPON_A_TIME: 'a',
    INVITATION: 'b',
    MASQUERADE_BALL: 'c',
    ROYAL_DECREE: 'd',
    MUSICAL_CHAIRS: 'e',
    PETS_REVENGE: 'f',
    LATE_TO_THE_BALL: 'g',
    POISONED_APPLE: 'h',
    CRYSTAL_CLEAR: 'i',
    UPSIDE_DOWN: 'j',
    DANCING_QUEENS: 'k',
    THE_PRINCE_ALWAYS_RINGS_TWICE: 'l',
    WEDDING_GIFT: 'm',
    AFTER_PARTY: 'n',
    BATHROOM_BREAK: 'o',
    SINGLE_FAIRY: 'p',
    BLIND_MANS_BLUFF: 'q',
    MIDNIGHT_MAKEOVER: 'r',
    PASS_THE_BOUQUET: 's',
    HAGGLE_WITH_THE_HAG: 't',
    ODDS_AND_EVENS: 'u',
    THE_SAME_OLD_STORY: 'eg',
    BEQUEATHED: 'eh',
    SURPRISE_WEDDING: 'ei',
    ITS_2_DRAFTY_IN_HERE: 'ej',
    POISONED_GIFT: 'ek',
    SECRET_BID: 'el',
    SUM_ENCHANTED_EVENING: 'em',
};

/** A Round Card as the entry's picker offers it: the letter printed on its card, in brackets, then its name. */
export function roundCardLabel(card: RoundCard, t: Translate): string {
    return `(${ROUND_CARD_LETTERS[card]}) ${t(roundCardNameKey(card))}`;
}

/**
 * The catalog key of a seat's Princess, or of the line said when it carries none, so a screen shows
 * one or the other without repeating the choice.
 */
export function princessLabelKey(princess: Princess | null): TranslationKey {
    return princess === null
        ? 'rebelPrincess.round.noPrincess'
        : `rebelPrincess.princess.${princess}`;
}
