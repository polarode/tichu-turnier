import MockAdapter from 'axios-mock-adapter';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import type { TichuGameInput } from '@/domain/tichu-game.domain.ts';
import type { NewTichuMatch } from '@/domain/tichu-match.domain.ts';
import { TichuMatchesRepository } from '@/tichu-matches-api/tichu-matches.repository.ts';
import { apiClient } from '@/shared/api/api-client.ts';

const MATCHES_URL = '/api/circles/mittag%20runde/tichu/matches';
const MATCH_URL = `${MATCHES_URL}/play-9`;

const lineUpWire = [
    { seat: 0, playerId: 'player-1', name: 'Anna', guestName: null },
    { seat: 1, playerId: null, name: null, guestName: 'Gerd' },
    { seat: 2, playerId: 'player-2', name: 'Ben', guestName: null },
    { seat: 3, playerId: 'player-3', name: 'Carl', guestName: null },
];

const lineUpDomain = [
    { seat: 0, participant: { kind: 'player', playerId: 'player-1', name: 'Anna' } },
    { seat: 1, participant: { kind: 'guest', name: 'Gerd' } },
    { seat: 2, participant: { kind: 'player', playerId: 'player-2', name: 'Ben' } },
    { seat: 3, participant: { kind: 'player', playerId: 'player-3', name: 'Carl' } },
];

const gameWire = {
    number: 1,
    recordedAt: '2026-11-29T19:30:00Z',
    beschiss: false,
    doubleWin: false,
    teams: [
        {
            baseScore: 60,
            score: 150,
            seats: [
                {
                    playerId: 'player-1',
                    name: 'Anna',
                    guestName: null,
                    position: 1,
                    call: 'GRAND',
                    bombs: 0,
                },
                {
                    playerId: null,
                    name: null,
                    guestName: 'Gerd',
                    position: 3,
                    call: 'NONE',
                    bombs: 1,
                },
            ],
        },
        {
            baseScore: 40,
            score: -50,
            seats: [
                {
                    playerId: 'player-2',
                    name: 'Ben',
                    guestName: null,
                    position: 2,
                    call: 'NONE',
                    bombs: 0,
                },
                {
                    playerId: 'player-3',
                    name: 'Carl',
                    guestName: null,
                    position: 4,
                    call: 'SMALL',
                    bombs: 0,
                },
            ],
        },
    ],
};

const gameDomain = {
    number: 1,
    recordedAt: new Date('2026-11-29T19:30:00Z'),
    beschiss: false,
    doubleWin: false,
    teams: [
        {
            baseScore: 60,
            score: 150,
            seats: [
                {
                    participant: { kind: 'player', playerId: 'player-1', name: 'Anna' },
                    position: 1,
                    call: 'GRAND',
                    bombs: 0,
                },
                {
                    participant: { kind: 'guest', name: 'Gerd' },
                    position: 3,
                    call: 'NONE',
                    bombs: 1,
                },
            ],
        },
        {
            baseScore: 40,
            score: -50,
            seats: [
                {
                    participant: { kind: 'player', playerId: 'player-2', name: 'Ben' },
                    position: 2,
                    call: 'NONE',
                    bombs: 0,
                },
                {
                    participant: { kind: 'player', playerId: 'player-3', name: 'Carl' },
                    position: 4,
                    call: 'SMALL',
                    bombs: 0,
                },
            ],
        },
    ],
};

/** A Match as the backend answers it: running, no winner, no Game yet unless overridden. */
function progressWire(overrides: Record<string, unknown> = {}) {
    return {
        playId: 'play-9',
        target: 500,
        status: 'RUNNING',
        winningSide: null,
        totals: [0, 0],
        tie: false,
        startedAt: '2026-11-29T19:00:00Z',
        lastActivityAt: '2026-11-29T19:00:00Z',
        finishedAt: null,
        lineUp: lineUpWire,
        games: [],
        ...overrides,
    };
}

const gameInput: TichuGameInput = {
    beschiss: false,
    teams: [
        {
            baseScore: 60,
            seats: [
                {
                    participant: { kind: 'player', playerId: 'player-1', name: 'Anna' },
                    position: 1,
                    call: 'GRAND',
                    bombs: 0,
                },
                {
                    participant: { kind: 'guest', name: 'Gerd' },
                    position: 3,
                    call: 'NONE',
                    bombs: 1,
                },
            ],
        },
        {
            baseScore: 40,
            seats: [
                {
                    participant: { kind: 'player', playerId: 'player-2', name: 'Ben' },
                    position: 2,
                    call: 'NONE',
                    bombs: 0,
                },
                {
                    participant: { kind: 'player', playerId: 'player-3', name: 'Carl' },
                    position: 4,
                    call: 'SMALL',
                    bombs: 0,
                },
            ],
        },
    ],
};

describe('TichuMatchesRepository', () => {
    let mock: MockAdapter;

    beforeEach(() => {
        mock = new MockAdapter(apiClient);
    });

    afterEach(() => {
        mock.restore();
    });

    it('creates a Match with its target and seats, keeping a Guest seat, and maps the progress', async () => {
        mock.onPost(MATCHES_URL).reply(201, progressWire());

        const newMatch: NewTichuMatch = {
            target: 500,
            seats: [
                { kind: 'player', playerId: 'player-1', name: 'Anna' },
                { kind: 'guest', name: 'Gerd' },
                { kind: 'player', playerId: 'player-2', name: 'Ben' },
                { kind: 'player', playerId: 'player-3', name: 'Carl' },
            ],
        };

        await expect(TichuMatchesRepository.create('mittag runde', newMatch)).resolves.toEqual({
            playId: 'play-9',
            target: 500,
            status: 'RUNNING',
            winningSide: null,
            totals: [0, 0],
            tie: false,
            startedAt: new Date('2026-11-29T19:00:00Z'),
            lastActivityAt: new Date('2026-11-29T19:00:00Z'),
            finishedAt: null,
            lineUp: lineUpDomain,
            games: [],
        });
        expect(JSON.parse(mock.history.post[0]!.data)).toEqual({
            target: 500,
            seats: [
                { playerId: 'player-1' },
                { guestName: 'Gerd' },
                { playerId: 'player-2' },
                { playerId: 'player-3' },
            ],
        });
    });

    it('reads a Match and maps its status, winning side, finish time and recorded Games', async () => {
        mock.onGet(MATCH_URL).reply(
            200,
            progressWire({
                status: 'WON',
                winningSide: 0,
                totals: [520, 310],
                lastActivityAt: '2026-11-29T20:10:00Z',
                finishedAt: '2026-11-29T20:10:00Z',
                games: [gameWire],
            }),
        );

        await expect(TichuMatchesRepository.get('mittag runde', 'play-9')).resolves.toEqual({
            playId: 'play-9',
            target: 500,
            status: 'WON',
            winningSide: 0,
            totals: [520, 310],
            tie: false,
            startedAt: new Date('2026-11-29T19:00:00Z'),
            lastActivityAt: new Date('2026-11-29T20:10:00Z'),
            finishedAt: new Date('2026-11-29T20:10:00Z'),
            lineUp: lineUpDomain,
            games: [gameDomain],
        });
    });

    it('records a Standalone-shaped Game into the Match and maps the Match progress', async () => {
        mock.onPost(`${MATCH_URL}/games`).reply(
            201,
            progressWire({ games: [gameWire], totals: [150, 0] }),
        );

        const progress = await TichuMatchesRepository.recordGame(
            'mittag runde',
            'play-9',
            gameInput,
        );

        expect(progress.games).toEqual([gameDomain]);
        expect(progress.totals).toEqual([150, 0]);
        expect(JSON.parse(mock.history.post[0]!.data)).toEqual({
            beschiss: false,
            teams: [
                {
                    baseScore: 60,
                    seats: [
                        { playerId: 'player-1', position: 1, call: 'GRAND', bombs: 0 },
                        { guestName: 'Gerd', position: 3, call: 'NONE', bombs: 1 },
                    ],
                },
                {
                    baseScore: 40,
                    seats: [
                        { playerId: 'player-2', position: 2, call: 'NONE', bombs: 0 },
                        { playerId: 'player-3', position: 4, call: 'SMALL', bombs: 0 },
                    ],
                },
            ],
        });
    });

    it('abandons a Match that has Games and maps its progress as abandoned, without a body', async () => {
        mock.onPost(`${MATCH_URL}/abandon`).reply(
            200,
            progressWire({ status: 'ABANDONED', games: [gameWire], totals: [150, -50] }),
        );

        const abandoned = await TichuMatchesRepository.abandon('mittag runde', 'play-9');

        expect(abandoned).toMatchObject({ status: 'ABANDONED', games: [gameDomain] });
        expect(mock.history.post[0]!.url).toBe(`${MATCH_URL}/abandon`);
        expect(mock.history.post[0]!.data).toBeUndefined();
    });

    it('answers null when abandoning a Match with no Game discards it (204 without a body)', async () => {
        mock.onPost(`${MATCH_URL}/abandon`).reply(204);

        await expect(TichuMatchesRepository.abandon('mittag runde', 'play-9')).resolves.toBeNull();
    });

    it('draws and reopens a Match on their own endpoints without a body', async () => {
        mock.onPost(`${MATCH_URL}/draw`).reply(
            200,
            progressWire({ status: 'DRAW', tie: true, finishedAt: '2026-11-29T20:20:00Z' }),
        );
        mock.onPost(`${MATCH_URL}/reopen`).reply(200, progressWire());

        const drawn = await TichuMatchesRepository.draw('mittag runde', 'play-9');
        const reopened = await TichuMatchesRepository.reopen('mittag runde', 'play-9');

        expect(drawn).toMatchObject({ status: 'DRAW', tie: true, winningSide: null });
        expect(reopened.status).toBe('RUNNING');
        expect(mock.history.post.map((request) => request.url)).toEqual([
            `${MATCH_URL}/draw`,
            `${MATCH_URL}/reopen`,
        ]);
        expect(mock.history.post.every((request) => request.data === undefined)).toBe(true);
    });

    it('rejects a Match whose status is not one the frontend knows, at the zod boundary', async () => {
        mock.onGet(MATCH_URL).reply(200, progressWire({ status: 'PAUSED' }));

        await expect(TichuMatchesRepository.get('mittag runde', 'play-9')).rejects.toThrow();
    });
});
