import type { TichuGameInput, TichuSeatInput } from '@/domain/tichu-game.domain.ts';
import type { Participant } from '@/domain/play.domain.ts';
import {
    complementBaseScore,
    doubleWinTeam,
    type PlayerSlot,
} from '@tichu/rules/game-form.model.ts';
import type { GameFormValues } from '@tichu/rules/game-schemas.ts';

/**
 * Builds the save payload from the grid's values and the four seated Participants. Seats 0–1
 * are Team 1 and seats 2–3 are Team 2, as in the grid. On a double win both base scores are
 * 0 and the losing seats carry no position (the server's rule, docs/adr/0004-game-results-derived-from-raw-player-facts.md).
 */
export function toTichuGameInput(
    values: GameFormValues,
    seats: readonly [Participant, Participant, Participant, Participant],
): TichuGameInput {
    const doubleWin = doubleWinTeam(values.positions);
    const baseTeam0 = doubleWin === null ? values.baseScoreTeam0 : 0;
    const baseTeam1 = doubleWin === null ? complementBaseScore(values.baseScoreTeam0, false) : 0;

    return {
        beschiss: values.beschiss,
        teams: [
            {
                baseScore: baseTeam0,
                seats: [seatInput(values, seats, 0), seatInput(values, seats, 1)],
            },
            {
                baseScore: baseTeam1,
                seats: [seatInput(values, seats, 2), seatInput(values, seats, 3)],
            },
        ],
    };
}

function seatInput(
    values: GameFormValues,
    seats: readonly [Participant, Participant, Participant, Participant],
    slot: PlayerSlot,
): TichuSeatInput {
    return {
        participant: seats[slot],
        position: values.positions[slot],
        call: values.calls[slot],
        bombs: values.bombs[slot],
    };
}
