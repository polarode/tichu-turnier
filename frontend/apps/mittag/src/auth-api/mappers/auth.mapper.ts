import type { Account, Credentials } from '@/domain/account.domain.ts';
import type { AccountDto, CredentialsRequestDto } from '@/auth-api/dtos/auth.dto.ts';

/** Pure mapping functions. Unit-tested in isolation (see `__tests__`). */
export function accountDtoToDomain(dto: AccountDto): Account {
    return {
        id: dto.id,
        email: dto.email,
        role: dto.role,
    };
}

/** Domain credentials → wire payload; keeps the DTO out of the hooks. */
export function credentialsToDto(credentials: Credentials): CredentialsRequestDto {
    return {
        email: credentials.email,
        password: credentials.password,
    };
}
