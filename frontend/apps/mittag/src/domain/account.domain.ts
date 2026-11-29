import { AccountRole } from '@/vocabulary/account-role.enum.ts';

/**
 * The signed-in Mittag account as the UI knows it. Deliberately minimal: the wire response
 * never carries password or token material, so neither does the domain model.
 */
export interface Account {
    id: string;
    email: string;
    role: AccountRole;
}

/** Credentials submitted to sign in to an Account. The repository maps them to the wire payload. */
export interface Credentials {
    email: string;
    password: string;
}

/** Whether the signed-in account is the Owner, the only role that reaches the Circle list. */
export function isOwner(account: Account | null | undefined): boolean {
    return account?.role === AccountRole.OWNER;
}
