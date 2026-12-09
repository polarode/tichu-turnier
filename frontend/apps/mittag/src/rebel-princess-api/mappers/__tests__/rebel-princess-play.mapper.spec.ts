import { describe, expect, it } from 'vitest';

import { rebelPrincessPlayDtoSchema } from '@/rebel-princess-api/dtos/rebel-princess-play.dto.ts';
import {
    newRebelPrincessPlayToDto,
    rebelPrincessPlayFromDto,
    rebelPrincessRoundInputToDto,
} from '@/rebel-princess-api/mappers/rebel-princess-play.mapper.ts';

describe('newRebelPrincessPlayToDto', () => {
    it('sends a Player seat with its playerId only and a Guest seat with its guestName only, in seat order', () => {
        expect(
            newRebelPrincessPlayToDto({
                seats: [
                    { kind: 'player', playerId: 'player-1', name: 'Anna' },
                    { kind: 'guest', name: 'Gerd' },
                    { kind: 'player', playerId: 'player-2', name: 'Ben' },
                ],
            }),
        ).toEqual({
            seats: [{ playerId: 'player-1' }, { guestName: 'Gerd' }, { playerId: 'player-2' }],
        });
    });
});

describe('rebelPrincessRoundInputToDto', () => {
    it('sends the card and each seat with its holder, its Proposals and its Princess, null when none', () => {
        expect(
            rebelPrincessRoundInputToDto({
                card: 'MASQUERADE_BALL',
                beschiss: true,
                seats: [
                    {
                        participant: { kind: 'player', playerId: 'player-1', name: 'Anna' },
                        proposals: 7,
                        princess: 'CINDERELLA',
                    },
                    {
                        participant: { kind: 'guest', name: 'Gerd' },
                        proposals: 8,
                        princess: null,
                    },
                ],
            }),
        ).toEqual({
            card: 'MASQUERADE_BALL',
            beschiss: true,
            seats: [
                { playerId: 'player-1', proposals: 7, princess: 'CINDERELLA' },
                { guestName: 'Gerd', proposals: 8, princess: null },
            ],
        });
    });
});

describe('rebelPrincessPlayFromDto', () => {
    const wire = rebelPrincessPlayDtoSchema.parse({
        playId: 'play-7',
        status: 'RUNNING',
        startedAt: '2026-12-01T18:00:00Z',
        lastActivityAt: '2026-12-01T18:40:00Z',
        finishedAt: null,
        participants: [
            { seat: 0, playerId: 'player-1', name: 'Anna', guestName: null },
            { seat: 1, playerId: null, name: null, guestName: 'Gerd' },
            { seat: 2, playerId: 'player-2', name: 'Ben', guestName: null },
        ],
        rounds: [
            {
                number: 1,
                card: 'MASQUERADE_BALL',
                beschiss: true,
                recordedAt: '2026-12-01T18:10:00Z',
                seats: [
                    { seat: 0, proposals: 5, princess: 'SNOW_WHITE' },
                    { seat: 1, proposals: 6, princess: null },
                    { seat: 2, proposals: 4, princess: null },
                ],
            },
            {
                number: 2,
                card: 'SINGLE_FAIRY',
                beschiss: false,
                recordedAt: '2026-12-01T18:40:00Z',
                seats: [
                    { seat: 0, proposals: 2, princess: null },
                    { seat: 1, proposals: 1, princess: 'ALICE' },
                    { seat: 2, proposals: 2, princess: null },
                ],
            },
        ],
        totals: [
            { seat: 0, total: 7, roundsPlayed: 2, average: 3.5 },
            { seat: 1, total: -2, roundsPlayed: 2, average: -1 },
        ],
        winners: [],
    });

    it('maps the progress with its times, participants, Rounds oldest first and standings', () => {
        expect(rebelPrincessPlayFromDto(wire)).toEqual({
            playId: 'play-7',
            status: 'RUNNING',
            startedAt: new Date('2026-12-01T18:00:00Z'),
            lastActivityAt: new Date('2026-12-01T18:40:00Z'),
            finishedAt: null,
            participants: [
                { seat: 0, participant: { kind: 'player', playerId: 'player-1', name: 'Anna' } },
                { seat: 1, participant: { kind: 'guest', name: 'Gerd' } },
                { seat: 2, participant: { kind: 'player', playerId: 'player-2', name: 'Ben' } },
            ],
            rounds: [
                {
                    number: 1,
                    card: 'MASQUERADE_BALL',
                    beschiss: true,
                    recordedAt: new Date('2026-12-01T18:10:00Z'),
                    seats: [
                        { seat: 0, proposals: 5, princess: 'SNOW_WHITE' },
                        { seat: 1, proposals: 6, princess: null },
                        { seat: 2, proposals: 4, princess: null },
                    ],
                },
                {
                    number: 2,
                    card: 'SINGLE_FAIRY',
                    beschiss: false,
                    recordedAt: new Date('2026-12-01T18:40:00Z'),
                    seats: [
                        { seat: 0, proposals: 2, princess: null },
                        { seat: 1, proposals: 1, princess: 'ALICE' },
                        { seat: 2, proposals: 2, princess: null },
                    ],
                },
            ],
            standings: [
                { seat: 0, total: 7, roundsPlayed: 2, average: 3.5 },
                { seat: 1, total: -2, roundsPlayed: 2, average: -1 },
            ],
            winners: [],
        });
    });

    it('reads a Round a backend from before the flag answers without the mark as not flagged', () => {
        const withoutMark = {
            ...wire,
            rounds: wire.rounds.map((round) => ({
                number: round.number,
                card: round.card,
                recordedAt: round.recordedAt,
                seats: round.seats,
            })),
        };

        const play = rebelPrincessPlayFromDto(rebelPrincessPlayDtoSchema.parse(withoutMark));

        expect(play.rounds.map((round) => round.beschiss)).toEqual([false, false]);
    });
});
