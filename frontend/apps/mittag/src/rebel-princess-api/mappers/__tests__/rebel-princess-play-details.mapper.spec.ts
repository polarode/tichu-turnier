import { describe, expect, it } from 'vitest';

import { rebelPrincessPlayDetailsFrom } from '@/rebel-princess-api/mappers/rebel-princess-play-details.mapper.ts';

/** The standings as the server sends them: the card reads only the seat and its total. */
const STANDINGS = [
    { seat: 0, total: 12, roundsPlayed: 3, average: 4 },
    { seat: 1, total: 9, roundsPlayed: 3, average: 3 },
    { seat: 2, total: 7, roundsPlayed: 3, average: 2.3333333333333335 },
];

const TOTALS = [
    { seat: 0, total: 12 },
    { seat: 1, total: 9 },
    { seat: 2, total: 7 },
];

describe('rebelPrincessPlayDetailsFrom', () => {
    it('maps the details of a finished Play: status, Round count, totals and winners', () => {
        expect(
            rebelPrincessPlayDetailsFrom({
                status: 'FINISHED',
                roundCount: 3,
                standings: STANDINGS,
                winnerSeats: [0],
            }),
        ).toEqual({
            status: 'FINISHED',
            roundCount: 3,
            standings: TOTALS,
            winnerSeats: [0],
        });
    });

    it('keeps only each standing’s seat and total, so the other fields never cost the card', () => {
        const details = rebelPrincessPlayDetailsFrom({
            status: 'FINISHED',
            roundCount: 3,
            standings: [{ seat: 0, total: 12 }],
            winnerSeats: [],
        });
        expect(details?.standings).toEqual([{ seat: 0, total: 12 }]);
    });

    it('keeps a running Play without winners', () => {
        expect(
            rebelPrincessPlayDetailsFrom({
                status: 'RUNNING',
                roundCount: 0,
                standings: [],
                winnerSeats: [],
            }),
        ).toEqual({ status: 'RUNNING', roundCount: 0, standings: [], winnerSeats: [] });
    });

    it('keeps a tie as several winner seats', () => {
        const details = rebelPrincessPlayDetailsFrom({
            status: 'FINISHED',
            roundCount: 5,
            standings: STANDINGS,
            winnerSeats: [0, 2],
        });
        expect(details?.winnerSeats).toEqual([0, 2]);
    });

    it('ignores the fields the card does not use', () => {
        expect(
            rebelPrincessPlayDetailsFrom({
                status: 'ABANDONED',
                roundCount: 1,
                standings: STANDINGS,
                winnerSeats: [],
                somethingNew: 'from a later backend',
            }),
        ).toEqual({ status: 'ABANDONED', roundCount: 1, standings: TOTALS, winnerSeats: [] });
    });

    it('reads null for a status it does not know', () => {
        expect(
            rebelPrincessPlayDetailsFrom({
                status: 'PAUSED',
                roundCount: 1,
                standings: [],
                winnerSeats: [],
            }),
        ).toBeNull();
    });

    it('reads null when a field the card shows is missing or has the wrong type', () => {
        expect(
            rebelPrincessPlayDetailsFrom({
                status: 'FINISHED',
                standings: STANDINGS,
                winnerSeats: [],
            }),
        ).toBeNull();
        expect(
            rebelPrincessPlayDetailsFrom({
                status: 'FINISHED',
                roundCount: '3',
                standings: STANDINGS,
                winnerSeats: [],
            }),
        ).toBeNull();
        expect(
            rebelPrincessPlayDetailsFrom({
                status: 'FINISHED',
                roundCount: 3,
                standings: [{ seat: 0 }],
                winnerSeats: [],
            }),
        ).toBeNull();
        expect(
            rebelPrincessPlayDetailsFrom({
                status: 'FINISHED',
                roundCount: 3,
                standings: STANDINGS,
                winnerSeats: [0, 'one'],
            }),
        ).toBeNull();
    });

    it('reads null for no details at all', () => {
        expect(rebelPrincessPlayDetailsFrom(null)).toBeNull();
        expect(rebelPrincessPlayDetailsFrom(undefined)).toBeNull();
        expect(rebelPrincessPlayDetailsFrom({ rounds: 3 })).toBeNull();
    });
});
