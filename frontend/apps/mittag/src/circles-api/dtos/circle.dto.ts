import { z } from 'zod';

import { CIRCLE_ACCESSES } from '@/vocabulary/circle-access.enum.ts';

/**
 * zod schemas describing the Circle wire format. Responses are parsed at the repository
 * boundary so a contract drift fails loudly instead of leaking `any` through the app.
 */
export const circleDtoSchema = z.object({
    id: z.string(),
    slug: z.string(),
    name: z.string(),
});

export type CircleDto = z.infer<typeof circleDtoSchema>;

export const circleViewDtoSchema = circleDtoSchema.extend({
    access: z.enum(CIRCLE_ACCESSES),
});

export type CircleViewDto = z.infer<typeof circleViewDtoSchema>;

/** `POST /api/circles` payload. */
export interface NewCircleRequestDto {
    name: string;
    slug: string;
    password: string;
}

/** `POST /api/circles/<slug>/login` payload: the Circle's Shared Login password. */
export interface CircleLoginRequestDto {
    password: string;
}
