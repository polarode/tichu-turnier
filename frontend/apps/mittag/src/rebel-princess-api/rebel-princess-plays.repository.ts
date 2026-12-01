import type {
    NewRebelPrincessPlay,
    RebelPrincessPlay,
    RebelPrincessRoundInput,
} from '@/domain/rebel-princess-play.domain.ts';
import { rebelPrincessPlayDtoSchema } from '@/rebel-princess-api/dtos/rebel-princess-play.dto.ts';
import {
    newRebelPrincessPlayToDto,
    rebelPrincessPlayFromDto,
    rebelPrincessRoundInputToDto,
} from '@/rebel-princess-api/mappers/rebel-princess-play.mapper.ts';
import { apiClient } from '@/shared/api/api-client.ts';

/**
 * The only layer that knows the Rebel Princess Play endpoints and wire DTOs. Every answer is parsed
 * with zod and mapped to the domain model. Slugs and Play ids are URL-encoded here so a caller can
 * pass them through unchanged.
 */
function playsUrl(slug: string): string {
    return `/api/circles/${encodeURIComponent(slug)}/rebel-princess/plays`;
}

function playUrl(slug: string, playId: string): string {
    return `${playsUrl(slug)}/${encodeURIComponent(playId)}`;
}

function roundUrl(slug: string, playId: string, number: number): string {
    return `${playUrl(slug, playId)}/rounds/${number}`;
}

/** Parses an answered progress with zod and maps it to the domain model. */
function toPlay(data: unknown): RebelPrincessPlay {
    return rebelPrincessPlayFromDto(rebelPrincessPlayDtoSchema.parse(data));
}

/** Starts a Play with its seats in order; the server answers the progress with 201. */
async function create(slug: string, input: NewRebelPrincessPlay): Promise<RebelPrincessPlay> {
    const { data } = await apiClient.post<unknown>(
        playsUrl(slug),
        newRebelPrincessPlayToDto(input),
    );
    return toPlay(data);
}

/** The Play's progress as the Circle sees it now. */
async function get(slug: string, playId: string): Promise<RebelPrincessPlay> {
    const { data } = await apiClient.get<unknown>(playUrl(slug, playId));
    return toPlay(data);
}

/** Records a Round at the end of the Play; the server answers the progress with 201. */
async function recordRound(
    slug: string,
    playId: string,
    input: RebelPrincessRoundInput,
): Promise<RebelPrincessPlay> {
    const { data } = await apiClient.post<unknown>(
        `${playUrl(slug, playId)}/rounds`,
        rebelPrincessRoundInputToDto(input),
    );
    return toPlay(data);
}

/** Replaces the Round with the given number; the server answers the progress with 200. */
async function correctRound(
    slug: string,
    playId: string,
    number: number,
    input: RebelPrincessRoundInput,
): Promise<RebelPrincessPlay> {
    const { data } = await apiClient.put<unknown>(
        roundUrl(slug, playId, number),
        rebelPrincessRoundInputToDto(input),
    );
    return toPlay(data);
}

/** Deletes the Round with the given number, without a body; the server answers the progress with 200. */
async function deleteRound(
    slug: string,
    playId: string,
    number: number,
): Promise<RebelPrincessPlay> {
    const { data } = await apiClient.delete<unknown>(roundUrl(slug, playId, number));
    return toPlay(data);
}

/** Finishes the Play, without a body; answers the progress. */
async function finish(slug: string, playId: string): Promise<RebelPrincessPlay> {
    const { data } = await apiClient.post<unknown>(`${playUrl(slug, playId)}/finish`);
    return toPlay(data);
}

/**
 * Discards the Play, without a body. Answers the progress as abandoned when the Play had Rounds, or
 * null (204, no body) when it had none: the server deleted it.
 */
async function discard(slug: string, playId: string): Promise<RebelPrincessPlay | null> {
    const response = await apiClient.post<unknown>(`${playUrl(slug, playId)}/discard`);
    if (response.status === 204) return null;
    return toPlay(response.data);
}

/** Reopens a finished Play, without a body; answers the progress. */
async function reopen(slug: string, playId: string): Promise<RebelPrincessPlay> {
    const { data } = await apiClient.post<unknown>(`${playUrl(slug, playId)}/reopen`);
    return toPlay(data);
}

export const RebelPrincessPlaysRepository = {
    create,
    get,
    recordRound,
    correctRound,
    deleteRound,
    finish,
    discard,
    reopen,
};
