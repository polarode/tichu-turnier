package mittag.rebelprincess.domain

/**
 * The Princess a player plays in a Round (glossary: Princess), named as the frontend names it (mittag ADR 0006): the
 * constant name is the stored key, so it never changes with the edition's art.
 */
enum class Princess {
    CINDERELLA,
    SNOW_WHITE,
    LITTLE_MERMAID,
    POCAHONTAS,
    SLEEPING_BEAUTY,
    ALICE,
    MULAN,
    SCHEHERAZADE,
    PEA_PRINCESS,
    ICE_PRINCESS,
    RED_RIDING_HOOD,
    SWAN_MAIDEN,
    ELDER_STEPSISTER,
    YOUNGER_STEPSISTER,
    EVIL_QUEEN,
    QUEEN_OF_HEARTS,
    SEA_WITCH,
    DARK_FAIRY,
}
