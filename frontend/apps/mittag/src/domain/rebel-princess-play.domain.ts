import type { Participant, PlaySeat } from '@/domain/play.domain.ts';
import type { Princess } from '@/vocabulary/princess.enum.ts';
import { REBEL_PRINCESS_PLAY_STATUSES } from '@/vocabulary/rebel-princess-play-status.enum.ts';
import type { RoundCard } from '@/vocabulary/round-card.enum.ts';

/** A Rebel Princess Play's status: still running, finished, or abandoned. */
export type RebelPrincessPlayStatus = (typeof REBEL_PRINCESS_PLAY_STATUSES)[number];

/** One seat's entry in a Round: its seat number, the Proposals it made and the Princess it played, if any. */
export interface RebelPrincessRoundSeat {
    seat: number;
    proposals: number;
    princess: Princess | null;
}

/**
 * One Round of a Play: its number (1 up), its Round Card, when it was recorded, whether it was flagged
 * Beschiss (the playful accusation at the table, which changes no total) and the seats in seat order.
 */
export interface RebelPrincessRound {
    number: number;
    card: RoundCard;
    recordedAt: Date;
    beschiss: boolean;
    seats: RebelPrincessRoundSeat[];
}

/** One participant's standing: the total of its Proposal points, the Rounds it sat in and its average. */
export interface RebelPrincessStanding {
    seat: number;
    total: number;
    roundsPlayed: number;
    average: number;
}

/** A seat's Proposal total in a listed Play; a card reads no average, so the lists carry none. */
export interface RebelPrincessSeatTotal {
    seat: number;
    total: number;
}

/**
 * What a Rebel Princess Play shows in the Circle's lists: its status, its number of Rounds, the total of
 * every seat that sat in a Round and the winner seats once it is finished (empty otherwise).
 */
export interface RebelPrincessPlayDetails {
    status: RebelPrincessPlayStatus;
    roundCount: number;
    standings: RebelPrincessSeatTotal[];
    winnerSeats: number[];
}

/**
 * A Rebel Princess Play as the Circle sees it: its status and times, the participants in seat order,
 * its Rounds oldest first, the standings and the winners (seats). `finishedAt` is set only once the
 * Play is over.
 */
export interface RebelPrincessPlay {
    playId: string;
    status: RebelPrincessPlayStatus;
    startedAt: Date;
    lastActivityAt: Date;
    finishedAt: Date | null;
    participants: PlaySeat[];
    rounds: RebelPrincessRound[];
    standings: RebelPrincessStanding[];
    winners: PlaySeat[];
}

/** What the table enters to start a Play: its 3 to 6 seats, in seat order. */
export interface NewRebelPrincessPlay {
    seats: Participant[];
}

/** One seat of a Round as the table enters it: who sat there, the Proposals and the Princess played. */
export interface RebelPrincessRoundSeatInput {
    participant: Participant;
    proposals: number;
    princess: Princess | null;
}

/** What the table enters for a Round: its Round Card, whether it was a Beschiss and every seat in seat order. */
export interface RebelPrincessRoundInput {
    card: RoundCard;
    beschiss: boolean;
    seats: RebelPrincessRoundSeatInput[];
}
