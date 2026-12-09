import MockAdapter from 'axios-mock-adapter';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import type {
    NewRebelPrincessPlay,
    RebelPrincessRoundInput,
} from '@/domain/rebel-princess-play.domain.ts';
import { RebelPrincessPlaysRepository } from '@/rebel-princess-api/rebel-princess-plays.repository.ts';
import { apiClient } from '@/shared/api/api-client.ts';

const PLAYS_URL = '/api/circles/mittag%20runde/rebel-princess/plays';
const PLAY_URL = `${PLAYS_URL}/play-7`;

const participantsWire = [
    { seat: 0, playerId: 'player-1', name: 'Anna', guestName: null },
    { seat: 1, playerId: null, name: null, guestName: 'Gerd' },
    { seat: 2, playerId: 'player-2', name: 'Ben', guestName: null },
];

const participantsDomain = [
    { seat: 0, participant: { kind: 'player', playerId: 'player-1', name: 'Anna' } },
    { seat: 1, participant: { kind: 'guest', name: 'Gerd' } },
    { seat: 2, participant: { kind: 'player', playerId: 'player-2', name: 'Ben' } },
];

const roundWire = {
    number: 1,
    card: 'MASQUERADE_BALL',
    beschiss: true,
    recordedAt: '2026-12-01T18:10:00Z',
    seats: [
        { seat: 0, proposals: 5, princess: 'SNOW_WHITE' },
        { seat: 1, proposals: 6, princess: null },
        { seat: 2, proposals: 4, princess: null },
    ],
};

const roundDomain = {
    number: 1,
    card: 'MASQUERADE_BALL',
    beschiss: true,
    recordedAt: new Date('2026-12-01T18:10:00Z'),
    seats: [
        { seat: 0, proposals: 5, princess: 'SNOW_WHITE' },
        { seat: 1, proposals: 6, princess: null },
        { seat: 2, proposals: 4, princess: null },
    ],
};

/** A Play as the backend answers it: running, no Round yet unless overridden. */
function progressWire(overrides: Record<string, unknown> = {}) {
    return {
        playId: 'play-7',
        status: 'RUNNING',
        startedAt: '2026-12-01T18:00:00Z',
        lastActivityAt: '2026-12-01T18:00:00Z',
        finishedAt: null,
        participants: participantsWire,
        rounds: [],
        totals: [],
        winners: [],
        ...overrides,
    };
}

const newPlay: NewRebelPrincessPlay = {
    seats: [
        { kind: 'player', playerId: 'player-1', name: 'Anna' },
        { kind: 'guest', name: 'Gerd' },
        { kind: 'player', playerId: 'player-2', name: 'Ben' },
    ],
};

const roundInput: RebelPrincessRoundInput = {
    card: 'MASQUERADE_BALL',
    beschiss: false,
    seats: [
        {
            participant: { kind: 'player', playerId: 'player-1', name: 'Anna' },
            proposals: 5,
            princess: 'SNOW_WHITE',
        },
        { participant: { kind: 'guest', name: 'Gerd' }, proposals: 6, princess: null },
        {
            participant: { kind: 'player', playerId: 'player-2', name: 'Ben' },
            proposals: 4,
            princess: null,
        },
    ],
};

const roundRequest = {
    card: 'MASQUERADE_BALL',
    beschiss: false,
    seats: [
        { playerId: 'player-1', proposals: 5, princess: 'SNOW_WHITE' },
        { guestName: 'Gerd', proposals: 6, princess: null },
        { playerId: 'player-2', proposals: 4, princess: null },
    ],
};

describe('RebelPrincessPlaysRepository', () => {
    let mock: MockAdapter;

    beforeEach(() => {
        mock = new MockAdapter(apiClient);
    });

    afterEach(() => {
        mock.restore();
    });

    it('starts a Play with the seats in order and maps the progress it answers with 201', async () => {
        mock.onPost(PLAYS_URL).reply(201, progressWire());

        const play = await RebelPrincessPlaysRepository.create('mittag runde', newPlay);

        expect(play).toEqual({
            playId: 'play-7',
            status: 'RUNNING',
            startedAt: new Date('2026-12-01T18:00:00Z'),
            lastActivityAt: new Date('2026-12-01T18:00:00Z'),
            finishedAt: null,
            participants: participantsDomain,
            rounds: [],
            standings: [],
            winners: [],
        });
        expect(JSON.parse(mock.history.post[0]!.data)).toEqual({
            seats: [{ playerId: 'player-1' }, { guestName: 'Gerd' }, { playerId: 'player-2' }],
        });
    });

    it('reads a Play and maps its Rounds, standings and winners', async () => {
        mock.onGet(PLAY_URL).reply(
            200,
            progressWire({
                status: 'FINISHED',
                lastActivityAt: '2026-12-01T19:00:00Z',
                finishedAt: '2026-12-01T19:00:00Z',
                rounds: [roundWire],
                totals: [{ seat: 0, total: 5, roundsPlayed: 1, average: 5 }],
                winners: [participantsWire[0]],
            }),
        );

        const play = await RebelPrincessPlaysRepository.get('mittag runde', 'play-7');

        expect(play.status).toBe('FINISHED');
        expect(play.finishedAt).toEqual(new Date('2026-12-01T19:00:00Z'));
        expect(play.rounds).toEqual([roundDomain]);
        expect(play.standings).toEqual([{ seat: 0, total: 5, roundsPlayed: 1, average: 5 }]);
        expect(play.winners).toEqual([participantsDomain[0]]);
    });

    it('records a Round with its card and each seat, and maps the progress it answers with 201', async () => {
        mock.onPost(`${PLAY_URL}/rounds`).reply(201, progressWire({ rounds: [roundWire] }));

        const play = await RebelPrincessPlaysRepository.recordRound(
            'mittag runde',
            'play-7',
            roundInput,
        );

        expect(play.rounds).toEqual([roundDomain]);
        expect(JSON.parse(mock.history.post[0]!.data)).toEqual(roundRequest);
    });

    it('corrects the Round with the given number on its own endpoint and maps the progress it answers with 200', async () => {
        mock.onPut(`${PLAY_URL}/rounds/3`).reply(200, progressWire({ rounds: [roundWire] }));

        const play = await RebelPrincessPlaysRepository.correctRound(
            'mittag runde',
            'play-7',
            3,
            roundInput,
        );

        expect(play.rounds).toEqual([roundDomain]);
        expect(JSON.parse(mock.history.put[0]!.data)).toEqual(roundRequest);
    });

    it('deletes the Round with the given number without a body and maps the progress it answers with 200', async () => {
        mock.onDelete(`${PLAY_URL}/rounds/3`).reply(200, progressWire());

        const play = await RebelPrincessPlaysRepository.deleteRound('mittag runde', 'play-7', 3);

        expect(play.rounds).toEqual([]);
        expect(mock.history.delete[0]!.url).toBe(`${PLAY_URL}/rounds/3`);
        expect(mock.history.delete[0]!.data).toBeUndefined();
    });

    it('finishes and reopens a Play on their own endpoints without a body', async () => {
        mock.onPost(`${PLAY_URL}/finish`).reply(200, progressWire({ status: 'FINISHED' }));
        mock.onPost(`${PLAY_URL}/reopen`).reply(200, progressWire());

        const finished = await RebelPrincessPlaysRepository.finish('mittag runde', 'play-7');
        const reopened = await RebelPrincessPlaysRepository.reopen('mittag runde', 'play-7');

        expect(finished.status).toBe('FINISHED');
        expect(reopened.status).toBe('RUNNING');
        expect(mock.history.post.map((request) => request.url)).toEqual([
            `${PLAY_URL}/finish`,
            `${PLAY_URL}/reopen`,
        ]);
        expect(mock.history.post.every((request) => request.data === undefined)).toBe(true);
    });

    it('maps a discarded Play that was abandoned, and answers null when the discard deleted it (204)', async () => {
        mock.onPost(`${PLAY_URL}/discard`).replyOnce(200, progressWire({ status: 'ABANDONED' }));
        mock.onPost(`${PLAY_URL}/discard`).replyOnce(204);

        const abandoned = await RebelPrincessPlaysRepository.discard('mittag runde', 'play-7');
        const deleted = await RebelPrincessPlaysRepository.discard('mittag runde', 'play-7');

        expect(abandoned).toMatchObject({ status: 'ABANDONED' });
        expect(deleted).toBeNull();
    });

    it('rejects a Play whose status is not one the frontend knows, at the zod boundary', async () => {
        mock.onGet(PLAY_URL).reply(200, progressWire({ status: 'PAUSED' }));

        await expect(RebelPrincessPlaysRepository.get('mittag runde', 'play-7')).rejects.toThrow();
    });

    it('rejects a Round whose card is not a Round Card of the vocabulary, at the zod boundary', async () => {
        mock.onGet(PLAY_URL).reply(
            200,
            progressWire({ rounds: [{ ...roundWire, card: 'NOT_A_CARD' }] }),
        );

        await expect(RebelPrincessPlaysRepository.get('mittag runde', 'play-7')).rejects.toThrow();
    });
});
