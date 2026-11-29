/** A Player of a Circle: a named person who can be seated at a Play. */
export interface Player {
    id: string;
    name: string;
}

/**
 * A name as the app keeps it: trimmed, inner spaces collapsed, case kept. The backend stores
 * the same form, so what the app shows and what it sends agree.
 */
export function normalizePlayerName(name: string): string {
    return name.trim().split(/\s+/).join(' ');
}

/** Whether two names are the same Player name: they differ at most in case and spacing. */
export function samePlayerName(a: string, b: string): boolean {
    return (
        normalizePlayerName(a).toLocaleLowerCase() === normalizePlayerName(b).toLocaleLowerCase()
    );
}
