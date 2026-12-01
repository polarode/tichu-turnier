import { clearDraft, readDraft, storeDraft } from '@tichu/rules/game-draft.ts';
import { emptyFormState } from '@tichu/rules/game-form.model.ts';
import { gameFieldsSchema, type GameFormValues } from '@tichu/rules/game-schemas.ts';
import { z } from 'zod';

import type { Participant } from '@/domain/play.domain.ts';
import type { Player } from '@/domain/player.domain.ts';
import type { Seats } from '@/features/games/tichu/seats.ts';

/**
 * A seat as the draft keeps it: a Circle Player by id only (their name comes from the Circle's
 * Player list when the draft is read), or a Guest by name, or an empty seat.
 */
const draftSeatSchema = z
    .discriminatedUnion('kind', [
        z.object({ kind: z.literal('player'), playerId: z.string() }),
        z.object({ kind: z.literal('guest'), name: z.string() }),
    ])
    .nullable();

const draftSeatsSchema = z.tuple([
    draftSeatSchema,
    draftSeatSchema,
    draftSeatSchema,
    draftSeatSchema,
]);

/** The unsaved Tichu Game of one Circle: the seats that link the two steps, and the grid values. */
const tichuDraftSchema = z.object({
    seats: draftSeatsSchema,
    values: gameFieldsSchema,
});

export type DraftSeat = z.infer<typeof draftSeatSchema>;
export type DraftSeats = z.infer<typeof draftSeatsSchema>;
export type TichuDraft = { seats: DraftSeats; values: GameFormValues };

const EMPTY_DRAFT_SEATS: DraftSeats = [null, null, null, null];

/** localStorage key of one Circle's Tichu draft. */
export function tichuDraftKey(slug: string): string {
    return `mittag.tichu.draft.${slug}`;
}

/** localStorage key of the line-up of a New Match, kept apart from the Standalone Game draft. */
export function tichuNewMatchDraftKey(slug: string): string {
    return `mittag.tichu.newMatch.${slug}`;
}

/** localStorage key of the draft of one Tichu Match, so a Match keeps its own unsaved Game. */
export function tichuMatchDraftKey(slug: string, playId: string): string {
    return `mittag.tichu.match.${slug}.${playId}`;
}

/** Reads the draft stored under `key` (a Circle or a Match draft key). */
export function readTichuDraft(key: string): TichuDraft | null {
    return readDraft(key, tichuDraftSchema);
}

/**
 * Stores the seats of the line-up under `key`, keeping the grid values already in the draft (or the
 * pristine grid when there is no draft yet).
 */
export function writeTichuSeats(key: string, seats: DraftSeats): void {
    const values = readTichuDraft(key)?.values ?? emptyFormState();
    storeDraft<TichuDraft>(key, { seats, values });
}

/**
 * Stores the grid values under `key`, keeping the seats of the draft. Without a draft there is no
 * line-up to keep beside them, so nothing is stored.
 */
export function writeTichuValues(key: string, values: GameFormValues): void {
    const draft = readTichuDraft(key);
    if (draft === null) return;
    storeDraft<TichuDraft>(key, { seats: draft.seats, values });
}

export function clearTichuDraft(key: string): void {
    clearDraft(key);
}

/** The draft's seats as the line-up holds them, or four empty seats without a draft. */
export function draftSeatsOf(draft: Pick<TichuDraft, 'seats'> | null): DraftSeats {
    return draft?.seats ?? EMPTY_DRAFT_SEATS;
}

/** The grid values the draft holds, or the pristine grid while it holds none. */
export function draftValuesOf(draft: TichuDraft | null): GameFormValues {
    return draft?.values ?? emptyFormState();
}

/** The line-up's seats as the draft stores them: a Player by id, a Guest by name. */
export function toDraftSeats(seats: Seats): DraftSeats {
    return [
        toDraftSeat(seats[0]),
        toDraftSeat(seats[1]),
        toDraftSeat(seats[2]),
        toDraftSeat(seats[3]),
    ];
}

function toDraftSeat(seat: Participant | null): DraftSeat {
    if (seat === null) return null;
    return seat.kind === 'player'
        ? { kind: 'player', playerId: seat.playerId }
        : { kind: 'guest', name: seat.name };
}

/**
 * The draft's seats with the Circle's current names. A Player no longer in the Circle's list
 * leaves an empty seat.
 */
export function seatsFromDraft(draftSeats: DraftSeats, players: readonly Player[]): Seats {
    return [
        toParticipant(draftSeats[0], players),
        toParticipant(draftSeats[1], players),
        toParticipant(draftSeats[2], players),
        toParticipant(draftSeats[3], players),
    ];
}

function toParticipant(seat: DraftSeat, players: readonly Player[]): Participant | null {
    if (seat === null) return null;
    if (seat.kind === 'guest') return { kind: 'guest', name: seat.name };
    const player = players.find((candidate) => candidate.id === seat.playerId);
    return player ? { kind: 'player', playerId: player.id, name: player.name } : null;
}

/** Four seated Participants in seat order: a full line-up. */
export type LineUp = [Participant, Participant, Participant, Participant];

/**
 * The full line-up the draft seats, with the Circle's current names, or null while a seat is
 * empty (a Player no longer in the Circle counts as empty).
 */
export function lineUpFromDraft(
    draft: Pick<TichuDraft, 'seats'> | null,
    players: readonly Player[],
): LineUp | null {
    const [a, b, c, d] = seatsFromDraft(draftSeatsOf(draft), players);
    return a && b && c && d ? [a, b, c, d] : null;
}
