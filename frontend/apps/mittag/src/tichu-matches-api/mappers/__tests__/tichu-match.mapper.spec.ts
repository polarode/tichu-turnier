import { describe, expect, it } from 'vitest';

import { tichuMatchDtoSchema } from '@/tichu-matches-api/dtos/tichu-match.dto.ts';
import {
    newTichuMatchToDto,
    tichuMatchFromDto,
} from '@/tichu-matches-api/mappers/tichu-match.mapper.ts';

describe('newTichuMatchToDto', () => {
    it('sends a Player seat with its playerId only and a Guest seat with its guestName only, in seat order', () => {
        expect(
            newTichuMatchToDto({
                target: 1000,
                seats: [
                    { kind: 'player', playerId: 'player-1', name: 'Anna' },
                    { kind: 'guest', name: 'Gerd' },
                    { kind: 'player', playerId: 'player-2', name: 'Ben' },
                    { kind: 'player', playerId: 'player-3', name: 'Carl' },
                ],
            }),
        ).toEqual({
            target: 1000,
            seats: [
                { playerId: 'player-1' },
                { guestName: 'Gerd' },
                { playerId: 'player-2' },
                { playerId: 'player-3' },
            ],
        });
    });
});

describe('tichuMatchFromDto', () => {
    const runningWire = tichuMatchDtoSchema.parse({
        playId: 'play-9',
        target: 1000,
        status: 'RUNNING',
        winningSide: null,
        totals: [0, 0],
        tie: false,
        startedAt: '2026-11-29T20:00:00+01:00',
        lastActivityAt: '2026-11-29T19:05:00Z',
        finishedAt: null,
        lineUp: [
            { seat: 0, playerId: 'player-1', name: 'Anna', guestName: null },
            { seat: 1, playerId: null, name: null, guestName: 'Gerd' },
            { seat: 2, playerId: 'player-2', name: 'Ben', guestName: null },
            { seat: 3, playerId: 'player-3', name: 'Carl', guestName: null },
        ],
        games: [],
    });

    it('keeps an unfinished Match without a finish time and maps a Guest seat of the line-up', () => {
        const match = tichuMatchFromDto(runningWire);

        expect(match.finishedAt).toBeNull();
        expect(match.startedAt.toISOString()).toBe('2026-11-29T19:00:00.000Z');
        expect(match.lineUp[1]).toEqual({ seat: 1, participant: { kind: 'guest', name: 'Gerd' } });
    });

    it('maps the doubleWin flag of each Game as the progress answers it', () => {
        const seat = (playerId: string, name: string, position: number) => ({
            playerId,
            name,
            guestName: null,
            position,
            call: 'NONE',
            bombs: 0,
        });
        const game = (number: number, doubleWin: boolean) =>
            tichuMatchDtoSchema.shape.games.element.parse({
                number,
                recordedAt: '2026-11-29T19:30:00Z',
                beschiss: false,
                doubleWin,
                teams: [
                    {
                        baseScore: doubleWin ? 0 : 60,
                        score: doubleWin ? 200 : 150,
                        seats: [seat('player-1', 'Anna', 1), seat('player-2', 'Ben', 2)],
                    },
                    {
                        baseScore: doubleWin ? 0 : 40,
                        score: doubleWin ? 0 : -50,
                        seats: [seat('player-3', 'Carl', 3), seat('player-4', 'Dora', 4)],
                    },
                ],
            });

        const match = tichuMatchFromDto({ ...runningWire, games: [game(1, false), game(2, true)] });

        expect(match.games.map((g) => g.doubleWin)).toEqual([false, true]);
    });
});
