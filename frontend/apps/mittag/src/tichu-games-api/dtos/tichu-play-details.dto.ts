import { z } from 'zod';

/**
 * The Tichu details of a recent Play (`details` of `/api/circles/<slug>/plays/recent`), as the
 * list reads them: each team's final score. Other fields are stripped, not validated.
 */
export const tichuPlayDetailsDtoSchema = z.object({
    teams: z.tuple([z.object({ score: z.number().int() }), z.object({ score: z.number().int() })]),
});

export type TichuPlayDetailsDto = z.infer<typeof tichuPlayDetailsDtoSchema>;
