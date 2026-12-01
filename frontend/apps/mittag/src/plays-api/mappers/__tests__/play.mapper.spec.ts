import { describe, expect, it } from 'vitest';

import { latestPlayFromDto, listedPlayFromDto } from '@/plays-api/mappers/play.mapper.ts';

describe('latestPlayFromDto', () => {
    it('maps a Player seat to a Player participant and a Guest seat to a Guest participant, in seat order', () => {
        expect(
            latestPlayFromDto({
                playId: 'play-7',
                startedAt: '2026-11-29T19:30:00Z',
                lastActivityAt: '2026-11-29T20:05:00Z',
                participants: [
                    { seat: 0, playerId: 'player-1', name: 'Anna', guestName: null },
                    { seat: 1, playerId: null, name: null, guestName: 'Gerd' },
                ],
            }),
        ).toEqual({
            playId: 'play-7',
            startedAt: new Date('2026-11-29T19:30:00Z'),
            lastActivityAt: new Date('2026-11-29T20:05:00Z'),
            participants: [
                { seat: 0, participant: { kind: 'player', playerId: 'player-1', name: 'Anna' } },
                { seat: 1, participant: { kind: 'guest', name: 'Gerd' } },
            ],
        });
    });

    it('parses the start and last activity times with their UTC offset', () => {
        const play = latestPlayFromDto({
            playId: 'play-8',
            startedAt: '2026-11-29T20:30:00+01:00',
            lastActivityAt: '2026-11-29T21:30:00+01:00',
            participants: [],
        });

        expect(play.startedAt.toISOString()).toBe('2026-11-29T19:30:00.000Z');
        expect(play.lastActivityAt.toISOString()).toBe('2026-11-29T20:30:00.000Z');
    });
});

describe('listedPlayFromDto', () => {
    it('maps each seat of a recent Play and keeps its Game Type, start and last activity time', () => {
        expect(
            listedPlayFromDto({
                playId: 'play-7',
                gameType: 'TICHU',
                startedAt: '2026-11-29T19:30:00Z',
                lastActivityAt: '2026-11-29T20:05:00Z',
                participants: [
                    { seat: 0, playerId: 'player-1', name: 'Anna', guestName: null },
                    { seat: 1, playerId: null, name: null, guestName: 'Gerd' },
                ],
                details: null,
            }),
        ).toEqual({
            playId: 'play-7',
            gameType: 'TICHU',
            startedAt: new Date('2026-11-29T19:30:00Z'),
            lastActivityAt: new Date('2026-11-29T20:05:00Z'),
            participants: [
                { seat: 0, participant: { kind: 'player', playerId: 'player-1', name: 'Anna' } },
                { seat: 1, participant: { kind: 'guest', name: 'Gerd' } },
            ],
            details: null,
        });
    });

    it('keeps a Game Type this frontend does not know and passes its details through untouched', () => {
        const details = { scores: [3, 1] };

        const play = listedPlayFromDto({
            playId: 'play-8',
            gameType: 'MAHJONG',
            startedAt: '2026-11-29T19:30:00Z',
            lastActivityAt: '2026-11-29T19:30:00Z',
            participants: [],
            details,
        });

        expect(play.gameType).toBe('MAHJONG');
        expect(play.details).toBe(details);
    });
});
