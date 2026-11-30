import { describe, expect, it } from 'vitest';

import { latestPlayFromDto } from '@/plays-api/mappers/play.mapper.ts';

describe('latestPlayFromDto', () => {
    it('maps a Player seat to a Player participant and a Guest seat to a Guest participant, in seat order', () => {
        expect(
            latestPlayFromDto({
                playId: 'play-7',
                startedAt: '2026-11-29T19:30:00Z',
                participants: [
                    { seat: 0, playerId: 'player-1', name: 'Anna', guestName: null },
                    { seat: 1, playerId: null, name: null, guestName: 'Gerd' },
                ],
            }),
        ).toEqual({
            playId: 'play-7',
            startedAt: new Date('2026-11-29T19:30:00Z'),
            participants: [
                { seat: 0, participant: { kind: 'player', playerId: 'player-1', name: 'Anna' } },
                { seat: 1, participant: { kind: 'guest', name: 'Gerd' } },
            ],
        });
    });

    it('parses the start time with its UTC offset', () => {
        const play = latestPlayFromDto({
            playId: 'play-8',
            startedAt: '2026-11-29T20:30:00+01:00',
            participants: [],
        });

        expect(play.startedAt.toISOString()).toBe('2026-11-29T19:30:00.000Z');
    });
});
