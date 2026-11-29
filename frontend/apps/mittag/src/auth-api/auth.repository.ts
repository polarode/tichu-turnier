import { accountDtoToDomain, credentialsToDto } from '@/auth-api/mappers/auth.mapper.ts';
import { accountDtoSchema } from '@/auth-api/dtos/auth.dto.ts';
import type { Account, Credentials } from '@/domain/account.domain.ts';
import { apiClient } from '@/shared/api/api-client.ts';

/**
 * The only layer that knows the auth endpoints and wire DTOs. Each function parses the
 * response with zod and maps it to a domain `Account`; the session itself lives in an
 * httpOnly cookie the browser attaches automatically.
 */
async function login(credentials: Credentials): Promise<Account> {
    const { data } = await apiClient.post<unknown>(
        '/api/auth/login',
        credentialsToDto(credentials),
    );
    return accountDtoToDomain(accountDtoSchema.parse(data));
}

/** The signed-in account; rejects with an `UNAUTHENTICATED` ApiError when nobody is signed in. */
async function session(): Promise<Account> {
    const { data } = await apiClient.get<unknown>('/api/auth/session');
    return accountDtoToDomain(accountDtoSchema.parse(data));
}

async function logout(): Promise<void> {
    await apiClient.post('/api/auth/logout');
}

export const AuthRepository = {
    login,
    session,
    logout,
};
