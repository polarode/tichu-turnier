import type { TeamTable } from '@/domain/game.domain.ts';

/** localStorage key of one game's draft at one table of one tournament. */
export function gameDraftKey(
    table: Pick<TeamTable, 'tournamentId' | 'roundNumber' | 'tableNumber'>,
    gameNumber: number,
): string {
    return `tichu.gameDraft.${table.tournamentId}.${table.roundNumber}.${table.tableNumber}.${gameNumber}`;
}
