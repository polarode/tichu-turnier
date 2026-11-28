import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';

import type { RulesKey } from './catalogs/en.ts';
import { gameFormSchema, type GameFormValues } from './game-schemas.ts';

/**
 * The react-hook-form instance for the game entry grid: the form schema is localized
 * through [t], so the grid's error messages come from the same catalog.
 */
export function useGameForm(defaultValues: GameFormValues, t: (key: RulesKey) => string) {
    return useForm<GameFormValues>({
        resolver: zodResolver(gameFormSchema(t)),
        defaultValues,
    });
}
