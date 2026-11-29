import {
    circleDtoToDomain,
    circleViewDtoToDomain,
    newCircleToDto,
} from '@/circles-api/mappers/circle.mapper.ts';
import {
    circleDtoSchema,
    circleViewDtoSchema,
    type CircleLoginRequestDto,
} from '@/circles-api/dtos/circle.dto.ts';
import type { Circle, CircleView, NewCircle } from '@/domain/circle.domain.ts';
import { apiClient } from '@/shared/api/api-client.ts';

/**
 * The only layer that knows the Circle endpoints and wire DTOs. Each function parses the
 * response with zod and maps it to the domain model. Slugs are URL-encoded here so a
 * caller can pass them through unchanged.
 */
function circleUrl(slug: string): string {
    return `/api/circles/${encodeURIComponent(slug)}`;
}

/** Every Circle, sorted by name; Owner only. */
async function list(): Promise<Circle[]> {
    const { data } = await apiClient.get<unknown>('/api/circles');
    return circleDtoSchema.array().parse(data).map(circleDtoToDomain);
}

/** Creates a Circle; a taken slug rejects with a `SLUG_TAKEN` ApiError anchored to `slug`. */
async function create(input: NewCircle): Promise<Circle> {
    const { data } = await apiClient.post<unknown>('/api/circles', newCircleToDto(input));
    return circleDtoToDomain(circleDtoSchema.parse(data));
}

/** One Circle with the caller's access to it; an unknown slug rejects with `NOT_FOUND`. */
async function get(slug: string): Promise<CircleView> {
    const { data } = await apiClient.get<unknown>(circleUrl(slug));
    return circleViewDtoToDomain(circleViewDtoSchema.parse(data));
}

/** Opens a Circle with its Shared Login password; a wrong one rejects with `INVALID_CREDENTIALS`. */
async function login(slug: string, password: string): Promise<CircleView> {
    const body: CircleLoginRequestDto = { password };
    const { data } = await apiClient.post<unknown>(`${circleUrl(slug)}/login`, body);
    return circleViewDtoToDomain(circleViewDtoSchema.parse(data));
}

/** Ends this Circle's Shared Login session in this browser. Other Circles stay open. */
async function logout(slug: string): Promise<void> {
    await apiClient.post(`${circleUrl(slug)}/logout`);
}

/** Renames a Circle. The slug stays fixed. */
async function rename(slug: string, name: string): Promise<Circle> {
    const { data } = await apiClient.patch<unknown>(circleUrl(slug), { name });
    return circleDtoToDomain(circleDtoSchema.parse(data));
}

/** Replaces the Circle's Shared Login password. */
async function setSharedLoginPassword(slug: string, password: string): Promise<void> {
    await apiClient.put(`${circleUrl(slug)}/shared-login`, { password });
}

export const CirclesRepository = {
    list,
    create,
    get,
    login,
    logout,
    rename,
    setSharedLoginPassword,
};
