import type { Circle, CircleView, NewCircle } from '@/domain/circle.domain.ts';
import type {
    CircleDto,
    CircleViewDto,
    NewCircleRequestDto,
} from '@/circles-api/dtos/circle.dto.ts';

/** Pure mapping functions. Unit-tested in isolation (see `__tests__`). */
export function circleDtoToDomain(dto: CircleDto): Circle {
    return {
        id: dto.id,
        slug: dto.slug,
        name: dto.name,
    };
}

export function circleViewDtoToDomain(dto: CircleViewDto): CircleView {
    return {
        ...circleDtoToDomain(dto),
        access: dto.access,
    };
}

/** Domain input → wire payload; keeps the DTO out of the hooks. */
export function newCircleToDto(input: NewCircle): NewCircleRequestDto {
    return {
        name: input.name,
        slug: input.slug,
        password: input.password,
    };
}
