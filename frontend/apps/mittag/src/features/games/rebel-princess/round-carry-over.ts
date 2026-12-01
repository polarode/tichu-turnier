import { participantOfSeat, type Participant, type PlaySeat } from '@/domain/play.domain.ts';
import type { RebelPrincessRound } from '@/domain/rebel-princess-play.domain.ts';
import { normalizePlayerName } from '@/domain/player.domain.ts';
import type { Princess } from '@/vocabulary/princess.enum.ts';

/** What the carry-over reads of a Play: its Rounds oldest first and its participants in seat order. */
interface PlayRounds {
    rounds: readonly RebelPrincessRound[];
    participants: readonly PlaySeat[];
}

/** The identity of a participant across Rounds: the Player's id, or the Guest's normalized name. */
function participantKey(participant: Participant): string {
    return participant.kind === 'player'
        ? `player:${participant.playerId}`
        : `guest:${normalizePlayerName(participant.name).toLocaleLowerCase()}`;
}

/**
 * The Princess every participant of the Play carries, keyed by participant: the one from its most
 * recent Round that had a Princess. A later Round without one does not clear it; a participant with no
 * Princess in any Round is absent. The line-up may change from one Round to the next, so the carry-over
 * follows the participant, not the seat number.
 */
function carriedByParticipant(play: PlayRounds): Map<string, Princess> {
    const carried = new Map<string, Princess>();
    for (let index = play.rounds.length - 1; index >= 0; index -= 1) {
        for (const seat of play.rounds[index]?.seats ?? []) {
            const participant = participantOfSeat(play, seat.seat);
            if (participant === undefined || seat.princess === null) continue;
            const key = participantKey(participant);
            if (!carried.has(key)) carried.set(key, seat.princess);
        }
    }
    return carried;
}

/** The Princess the given participant starts a new Round with, or null when it carries none. */
export function carriedPrincessOf(
    play: PlayRounds,
    participant: Participant | null,
): Princess | null {
    if (participant === null) return null;
    return carriedByParticipant(play).get(participantKey(participant)) ?? null;
}

/** The Princess each seat of a new line-up starts the Round with, in the order the seats are given. */
export function carriedPrincesses(
    play: PlayRounds,
    seats: readonly (Participant | null)[],
): (Princess | null)[] {
    const carried = carriedByParticipant(play);
    return seats.map((seat) =>
        seat === null ? null : (carried.get(participantKey(seat)) ?? null),
    );
}
