/** The Tichu Points a grand Tichu call and a double win are worth in a game. */
export interface ScoringBonuses {
    grandTichuBonus: number;
    doubleWinBonus: number;
}

/** The standard rules: a grand Tichu and a double win are each worth 200 Tichu Points. */
export const STANDARD_BONUSES: ScoringBonuses = { grandTichuBonus: 200, doubleWinBonus: 200 };
