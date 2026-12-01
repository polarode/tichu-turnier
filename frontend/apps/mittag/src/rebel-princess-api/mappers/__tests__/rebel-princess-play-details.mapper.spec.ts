import { describe, expect, it } from 'vitest';

import { rebelPrincessPlayDetailsFrom } from '@/rebel-princess-api/mappers/rebel-princess-play-details.mapper.ts';

const STANDINGS = [
    { seat: 0, total: 12, roundsPlayed: 3, average: 4 },
    { seat: 1, total: 9, roundsPlayed: 3, average: 3 },
    { seat: 2, total: 7, roundsPlayed: 3, average: 2.3333333333333335 },
];

describe('rebelPrincessPlayDetailsFrom', () => {
    it('maps the details of a finished Play: status, Round count, standings and winners', () => {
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
            standings: STANDINGS,
            winnerSeats: [0],
        });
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
        ).toEqual({ status: 'ABANDONED', roundCount: 1, standings: STANDINGS, winnerSeats: [] });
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

    it('reads null when a required field is missing or has the wrong type', () => {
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
                standings: [{ seat: 0, total: 12 }],
                winnerSeats: [],
            }),
        ).toBeNull();
    });

    it('reads null for no details at all', () => {
        expect(rebelPrincessPlayDetailsFrom(null)).toBeNull();
        expect(rebelPrincessPlayDetailsFrom(undefined)).toBeNull();
        expect(rebelPrincessPlayDetailsFrom({ rounds: 3 })).toBeNull();
    });
});
