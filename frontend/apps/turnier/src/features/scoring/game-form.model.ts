import type {
    GameWriteInput,
    Matchup,
    PlayerResultInput,
    RecordedGame,
} from '@/domain/game.domain.ts';
import {
    complementBaseScore,
    doubleWinTeam,
    isCompleteResult,
    type GameFormState,
    type PlayerSlot,
    PLAYER_SLOTS,
    teamOfSlot,
} from '@tichu/rules/game-form.model.ts';

/**
 * Turnier's side of the game entry grid model: the Victory Points and the mapping of
 * grid slots to Matchup ids and back. The pure scoring model lives in `@tichu/rules`.
 */

/**
 * The Victory Points each team gets for this game, for [team0, team1], or null
 * while the result is incomplete. A double win is 3 to the winners and 0 to the
 * other team even on levelled [totals]; otherwise the team ahead on points gets 2
 * and the other 0, and a tie gives 1 each. Mirrors the server (ADR 0004).
 */
export function victoryPoints(
    state: GameFormState,
    totals: [number, number],
): [number, number] | null {
    if (!isCompleteResult(state.positions)) return null;
    const dw = doubleWinTeam(state.positions);
    if (dw !== null) return dw === 0 ? [3, 0] : [0, 3];
    if (totals[0] === totals[1]) return [1, 1];
    return totals[0] > totals[1] ? [2, 0] : [0, 2];
}

/**
 * Builds the write payload from the grid state and the game's [matchup] (the two
 * playing teams and their rosters). Groups the four slots back into the two
 * teams; on a double win both base scores are 0 and the losing players carry no
 * position (ADR 0004). [version] null → create.
 */
export function toWriteInput(
    state: GameFormState,
    matchup: Matchup,
    gameNumber: number,
    version: number | null,
): GameWriteInput {
    const dw = doubleWinTeam(state.positions);
    const baseTeam0 = dw === null ? state.baseScoreTeam0 : 0;
    const baseTeam1 = dw === null ? complementBaseScore(state.baseScoreTeam0, false) : 0;

    return {
        gameNumber,
        beschiss: state.beschiss,
        version,
        teams: [
            {
                teamId: matchup[0].teamId,
                baseScore: baseTeam0,
                players: [
                    slotToPlayer(state, 0, matchup[0].players[0].playerId),
                    slotToPlayer(state, 1, matchup[0].players[1].playerId),
                ],
            },
            {
                teamId: matchup[1].teamId,
                baseScore: baseTeam1,
                players: [
                    slotToPlayer(state, 2, matchup[1].players[0].playerId),
                    slotToPlayer(state, 3, matchup[1].players[1].playerId),
                ],
            },
        ],
    };
}

function slotToPlayer(state: GameFormState, slot: PlayerSlot, playerId: string): PlayerResultInput {
    return {
        playerId,
        position: state.positions[slot],
        call: state.calls[slot],
        bombs: state.bombs[slot],
    };
}

/**
 * Rebuilds grid state from a stored game, for edit mode. Deliberately order-
 * independent: players are matched by id (not by the stored team/player order)
 * and the slot-0 team's base score is found by team id, so a stored game whose
 * `team1`/`team2` order differs from the [matchup]'s seat order still loads each
 * player and the base slider onto the correct slot. Do not replace
 * these id lookups with positional access.
 */
export function fromRecordedGame(game: RecordedGame, matchup: Matchup): GameFormState {
    const positions: GameFormState['positions'] = [null, null, null, null];
    const calls: GameFormState['calls'] = ['NONE', 'NONE', 'NONE', 'NONE'];
    const bombs: GameFormState['bombs'] = [0, 0, 0, 0];

    const recordedById = new Map(
        game.teams.flatMap((team) => team.players.map((p) => [p.playerId, p] as const)),
    );
    for (const slot of PLAYER_SLOTS) {
        const team = matchup[teamOfSlot(slot)];
        const playerId = team.players[slot % 2 === 0 ? 0 : 1].playerId;
        const recorded = recordedById.get(playerId);
        if (recorded) {
            positions[slot] = recorded.position;
            calls[slot] = recorded.call;
            bombs[slot] = recorded.bombs;
        }
    }

    const team0 = game.teams.find((t) => t.teamId === matchup[0].teamId);
    return {
        positions,
        calls,
        bombs,
        baseScoreTeam0: team0?.baseScore ?? 50,
        beschiss: game.beschiss,
    };
}
