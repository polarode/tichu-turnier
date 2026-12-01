/**
 * The Princess a player plays in Rebel Princess (glossary: Princess). Keyed by name like the
 * Round Cards (mittag ADR 0006); the backend gets the matching enum when Rounds store a Princess.
 */
export const Princess = {
    CINDERELLA: 'CINDERELLA',
    SNOW_WHITE: 'SNOW_WHITE',
    LITTLE_MERMAID: 'LITTLE_MERMAID',
    POCAHONTAS: 'POCAHONTAS',
    SLEEPING_BEAUTY: 'SLEEPING_BEAUTY',
    ALICE: 'ALICE',
    MULAN: 'MULAN',
    SCHEHERAZADE: 'SCHEHERAZADE',
    PEA_PRINCESS: 'PEA_PRINCESS',
    ICE_PRINCESS: 'ICE_PRINCESS',
    RED_RIDING_HOOD: 'RED_RIDING_HOOD',
    SWAN_MAIDEN: 'SWAN_MAIDEN',
    ELDER_STEPSISTER: 'ELDER_STEPSISTER',
    YOUNGER_STEPSISTER: 'YOUNGER_STEPSISTER',
    EVIL_QUEEN: 'EVIL_QUEEN',
    QUEEN_OF_HEARTS: 'QUEEN_OF_HEARTS',
    SEA_WITCH: 'SEA_WITCH',
    DARK_FAIRY: 'DARK_FAIRY',
} as const;

export type Princess = (typeof Princess)[keyof typeof Princess];

export const PRINCESSES = [
    Princess.CINDERELLA,
    Princess.SNOW_WHITE,
    Princess.LITTLE_MERMAID,
    Princess.POCAHONTAS,
    Princess.SLEEPING_BEAUTY,
    Princess.ALICE,
    Princess.MULAN,
    Princess.SCHEHERAZADE,
    Princess.PEA_PRINCESS,
    Princess.ICE_PRINCESS,
    Princess.RED_RIDING_HOOD,
    Princess.SWAN_MAIDEN,
    Princess.ELDER_STEPSISTER,
    Princess.YOUNGER_STEPSISTER,
    Princess.EVIL_QUEEN,
    Princess.QUEEN_OF_HEARTS,
    Princess.SEA_WITCH,
    Princess.DARK_FAIRY,
] as const;
