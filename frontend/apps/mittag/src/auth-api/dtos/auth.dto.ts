import { z } from 'zod';

import { ACCOUNT_ROLES } from '@/vocabulary/account-role.enum.ts';

/**
 * zod schemas describing the auth wire format. Responses are parsed at the repository
 * boundary so a contract drift fails loudly instead of leaking `any` through the app.
 */
export const accountDtoSchema = z.object({
    id: z.string(),
    email: z.string(),
    role: z.enum(ACCOUNT_ROLES),
});

export type AccountDto = z.infer<typeof accountDtoSchema>;

/** Login wire payload: email and password. The server decides what it accepts. */
export interface CredentialsRequestDto {
    email: string;
    password: string;
}
