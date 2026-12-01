import { z } from 'zod';

import { gameFieldsSchema, type GameFormValues } from './game-schemas.ts';

/**
 * An unsaved game entry kept on this device, so a reload or a discarded tab on a phone does
 * not lose it. [baseVersion] is the stored version the entry started from (null for a game
 * not saved yet), so a draft that a newer saved game overtook can be recognised.
 */
export interface GameDraft {
    baseVersion: number | null;
    values: GameFormValues;
}

export const gameDraftSchema = z.object({
    baseVersion: z.number().int().nullable(),
    values: gameFieldsSchema,
});

/**
 * Best-effort localStorage access, like the stored preferences: reads validate the stored
 * draft against the caller's schema and every direction swallows storage errors, so blocked
 * or full storage never breaks the entry form.
 */
export function readDraft<S extends z.ZodType>(key: string, schema: S): z.infer<S> | null {
    if (typeof window === 'undefined') return null;
    try {
        const stored = window.localStorage.getItem(key);
        if (stored === null) return null;
        const parsed = schema.safeParse(JSON.parse(stored));
        return parsed.success ? parsed.data : null;
    } catch {
        return null;
    }
}

export function storeDraft<T>(key: string, draft: T): void {
    if (typeof window === 'undefined') return;
    try {
        window.localStorage.setItem(key, JSON.stringify(draft));
    } catch {
        // Keeping the draft is best-effort; never break the entry form over it.
    }
}

export function clearDraft(key: string): void {
    if (typeof window === 'undefined') return;
    try {
        window.localStorage.removeItem(key);
    } catch {
        // Nothing stored, or storage blocked: there is no draft to clear.
    }
}

/**
 * Clears every draft whose key starts with [prefix], best-effort like [clearDraft]: a game that keeps
 * one draft per entry, such as one per Round, drops them all when the entries they belong to move.
 */
export function clearDraftsWithPrefix(prefix: string): void {
    if (typeof window === 'undefined') return;
    try {
        const matching: string[] = [];
        for (let index = 0; index < window.localStorage.length; index += 1) {
            const key = window.localStorage.key(index);
            if (key !== null && key.startsWith(prefix)) matching.push(key);
        }
        for (const key of matching) window.localStorage.removeItem(key);
    } catch {
        // Best-effort like the other helpers; blocked storage never breaks an entry form.
    }
}
