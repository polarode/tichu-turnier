import type { Player } from '@/domain/player.domain.ts';
import type { NewPlayerRequestDto, PlayerDto } from '@/players-api/dtos/player.dto.ts';

/** Pure mapping functions. Unit-tested in isolation (see `__tests__`). */
export function playerDtoToDomain(dto: PlayerDto): Player {
    return {
        id: dto.id,
        name: dto.name,
    };
}

/** Domain name → wire payload; keeps the DTO out of the hooks. */
export function newPlayerToDto(name: string): NewPlayerRequestDto {
    return { name };
}
