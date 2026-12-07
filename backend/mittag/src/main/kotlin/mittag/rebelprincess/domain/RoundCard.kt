package mittag.rebelprincess.domain

/**
 * A Rebel Princess Round Card. The constant name is the stored key (ADR 0006), so it never
 * changes with the edition's printed letter. Each constant is documented with its English name.
 */
enum class RoundCard {
    /** Once Upon a Time */
    ONCE_UPON_A_TIME,

    /** Invitation */
    INVITATION,

    /** Masquerade Ball */
    MASQUERADE_BALL,

    /** Royal Decree */
    ROYAL_DECREE,

    /** Musical Chairs */
    MUSICAL_CHAIRS,

    /** Pets' Revenge */
    PETS_REVENGE,

    /** Late to the Ball */
    LATE_TO_THE_BALL,

    /** Poisoned Apple */
    POISONED_APPLE,

    /** Crystal Clear */
    CRYSTAL_CLEAR,

    /** Upside Down */
    UPSIDE_DOWN,

    /** Dancing Queens */
    DANCING_QUEENS,

    /** The Prince Always Rings Twice */
    THE_PRINCE_ALWAYS_RINGS_TWICE,

    /** Wedding Gift */
    WEDDING_GIFT,

    /** After-party */
    AFTER_PARTY,

    /** Bathroom Break */
    BATHROOM_BREAK,

    /** Single Fairy */
    SINGLE_FAIRY,

    /** Blind Man's Bluff */
    BLIND_MANS_BLUFF,

    /** Midnight Makeover */
    MIDNIGHT_MAKEOVER,

    /** Pass the Bouquet! */
    PASS_THE_BOUQUET,

    /** Haggle with the Hag */
    HAGGLE_WITH_THE_HAG,

    /** Odds and Evens; the last base game (2nd edition) card, the expansion's non-team cards follow. */
    ODDS_AND_EVENS,

    /** The Same Old Story */
    THE_SAME_OLD_STORY,

    /** Bequeathed */
    BEQUEATHED,

    /** Surprise Wedding */
    SURPRISE_WEDDING,

    /** It's 2 Drafty in Here */
    ITS_2_DRAFTY_IN_HERE,

    /** Poisoned Gift */
    POISONED_GIFT,

    /** Secret Bid */
    SECRET_BID,

    /** Sum Enchanted Evening */
    SUM_ENCHANTED_EVENING;

    /**
     * The inclusive range the sum of a Round's Proposals must lie in, for a Round with
     * [players] seated players. Throws [RebelPrincessRuleViolation] outside 3 to 6 players.
     */
    fun proposalRange(players: Int): IntRange {
        val c = cardsPerSuit(players)
        // Tricks each player takes; a matched bid under Secret Bid counts -1 Proposal per trick.
        val tricksPerPlayer = 4 * c / players
        return when (this) {
            // Pets count 1 each like Princes, but the Frog counts 6 instead of 5.
            PETS_REVENGE -> (2 * c + 5)..(2 * c + 5)
            // A matched Prince and Queen pair counts 3, so the top end is three times the base.
            DANCING_QUEENS -> (c + 5)..(3 * c + 5)
            // Princes double, except for the leader(s), so the top end is twice the base.
            BATHROOM_BREAK -> (c + 5)..(2 * c + 5)
            // Each Fairy counts -1, which pins the total to 5.
            SINGLE_FAIRY -> 5..5
            // Princes count -1 each and the Frog 5, which pins the total to 5 minus the cards per suit.
            THE_SAME_OLD_STORY -> (5 - c)..(5 - c)
            // A matched bid counts -1 Proposal per trick, so the bottom end is minus the tricks per player.
            SECRET_BID -> (-tricksPerPlayer)..(c + 5)
            // Each player lays a card below 8 aside before the first trick, a Prince among them if they
            // choose, and a Prince nobody wins scores nothing. The Frog is the 8, so it cannot go.
            SUM_ENCHANTED_EVENING -> (c + 5 - players)..(c + 5)
            // Every other card: each Prince 1, the Frog 5.
            else -> (c + 5)..(c + 5)
        }
    }

    private fun cardsPerSuit(players: Int): Int = when (players) {
        3 -> 9
        4, 5 -> 10
        6 -> 12
        else -> throw RebelPrincessRuleViolation(
            RebelPrincessRule.PLAYER_COUNT,
            "A Round has 3 to 6 players, got $players.",
        )
    }
}
