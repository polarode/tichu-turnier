/**
 * What the signed-in caller may do in a Circle, as the backend reports it on
 * `GET /api/circles/<slug>`. Mirrors the backend enum so the domain model, the DTO schema
 * and the UI reference one source of truth.
 */
export const CircleAccess = {
    OWNER: 'OWNER',
    CIRCLE_ADMIN: 'CIRCLE_ADMIN',
    SHARED_LOGIN: 'SHARED_LOGIN',
} as const;

export type CircleAccess = (typeof CircleAccess)[keyof typeof CircleAccess];

export const CIRCLE_ACCESSES = [
    CircleAccess.OWNER,
    CircleAccess.CIRCLE_ADMIN,
    CircleAccess.SHARED_LOGIN,
] as const;
