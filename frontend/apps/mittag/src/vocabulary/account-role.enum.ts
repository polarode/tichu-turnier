/**
 * Authority level of a Mittag account. Mirrors the backend enum so the domain model, the
 * DTO schema and the UI reference one source of truth.
 */
export const AccountRole = {
    OWNER: 'OWNER',
} as const;

export type AccountRole = (typeof AccountRole)[keyof typeof AccountRole];

export const ACCOUNT_ROLES = [AccountRole.OWNER] as const;
