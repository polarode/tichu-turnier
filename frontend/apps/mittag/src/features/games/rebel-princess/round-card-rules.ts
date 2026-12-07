import type { RoundCard } from '@/vocabulary/round-card.enum.ts';

/** The inclusive range the sum of a Round's Proposals may lie in. */
export interface ProposalRange {
    min: number;
    max: number;
}

/**
 * Mirrors the backend's `RoundCard.proposalRange`, so the Round entry can show the allowed sum before
 * the server checks it. Returns null outside 3 to 6 players. Keep it in step with the backend.
 */
export function proposalRange(card: RoundCard, players: number): ProposalRange | null {
    const cardsPerSuit = cardsPerSuitFor(players);
    if (cardsPerSuit === null) return null;
    // Tricks each player takes; a matched bid under Secret Bid counts -1 Proposal per trick.
    const tricksPerPlayer = (4 * cardsPerSuit) / players;
    const base = cardsPerSuit + 5;
    switch (card) {
        case 'PETS_REVENGE':
            return exact(2 * cardsPerSuit + 5);
        case 'DANCING_QUEENS':
            return { min: base, max: 3 * cardsPerSuit + 5 };
        case 'BATHROOM_BREAK':
            return { min: base, max: 2 * cardsPerSuit + 5 };
        case 'SINGLE_FAIRY':
            return exact(5);
        case 'THE_SAME_OLD_STORY':
            return exact(5 - cardsPerSuit);
        case 'SECRET_BID':
            return { min: -tricksPerPlayer, max: base };
        // Each player lays a card below 8 aside before the first trick, a Prince among them if they
        // choose, and a Prince nobody wins scores nothing.
        case 'SUM_ENCHANTED_EVENING':
            return { min: base - players, max: base };
        default:
            return exact(base);
    }
}

function exact(value: number): ProposalRange {
    return { min: value, max: value };
}

function cardsPerSuitFor(players: number): number | null {
    switch (players) {
        case 3:
            return 9;
        case 4:
        case 5:
            return 10;
        case 6:
            return 12;
        default:
            return null;
    }
}
