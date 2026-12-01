import type { TichuGameInput } from '@/domain/tichu-game.domain.ts';
import type { NewTichuMatch, TichuMatch } from '@/domain/tichu-match.domain.ts';
import { tichuMatchDtoSchema } from '@/tichu-matches-api/dtos/tichu-match.dto.ts';
import {
    tichuMatchFromDto,
    newTichuMatchToDto,
} from '@/tichu-matches-api/mappers/tichu-match.mapper.ts';
import { tichuGameInputToDto } from '@/tichu-games-api/mappers/tichu-game.mapper.ts';
import { apiClient } from '@/shared/api/api-client.ts';

/**
 * The only layer that knows the Tichu Match endpoints and wire DTOs. Every answer is parsed
 * with zod and mapped to the domain model. Slugs and Play ids are URL-encoded here so a caller
 * can pass them through unchanged.
 */
function matchesUrl(slug: string): string {
    return `/api/circles/${encodeURIComponent(slug)}/tichu/matches`;
}

function matchUrl(slug: string, playId: string): string {
    return `${matchesUrl(slug)}/${encodeURIComponent(playId)}`;
}

/** Parses an answered progress with zod and maps it to the domain model. */
function toMatch(data: unknown): TichuMatch {
    return tichuMatchFromDto(tichuMatchDtoSchema.parse(data));
}

/** Starts a Match for the target and the four seats; the server answers its progress with 201. */
async function create(slug: string, input: NewTichuMatch): Promise<TichuMatch> {
    const { data } = await apiClient.post<unknown>(matchesUrl(slug), newTichuMatchToDto(input));
    return toMatch(data);
}

/** The Match's progress as the Circle sees it now. */
async function get(slug: string, playId: string): Promise<TichuMatch> {
    const { data } = await apiClient.get<unknown>(matchUrl(slug, playId));
    return toMatch(data);
}

/** Records one Game into the Match with the Standalone Game body; answers the Match's progress with 201. */
async function recordGame(
    slug: string,
    playId: string,
    input: TichuGameInput,
): Promise<TichuMatch> {
    const { data } = await apiClient.post<unknown>(
        `${matchUrl(slug, playId)}/games`,
        tichuGameInputToDto(input),
    );
    return toMatch(data);
}

/**
 * Ends the Match as abandoned, without a body. Answers the progress, or null (204, no body) when the
 * Match had no Game: the server discarded it.
 */
async function abandon(slug: string, playId: string): Promise<TichuMatch | null> {
    const response = await apiClient.post<unknown>(`${matchUrl(slug, playId)}/abandon`);
    if (response.status === 204) return null;
    return toMatch(response.data);
}

/** Ends the Match as a draw, without a body; answers the progress. */
async function draw(slug: string, playId: string): Promise<TichuMatch> {
    const { data } = await apiClient.post<unknown>(`${matchUrl(slug, playId)}/draw`);
    return toMatch(data);
}

/** Reopens a finished Match, without a body; answers the progress. */
async function reopen(slug: string, playId: string): Promise<TichuMatch> {
    const { data } = await apiClient.post<unknown>(`${matchUrl(slug, playId)}/reopen`);
    return toMatch(data);
}

export const TichuMatchesRepository = {
    create,
    get,
    recordGame,
    abandon,
    draw,
    reopen,
};
