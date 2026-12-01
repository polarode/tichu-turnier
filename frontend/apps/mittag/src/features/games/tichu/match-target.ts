/** The Target of a Match: a multiple of 50 from 100 to 10000, which is also what the custom field accepts. */
export const TARGET_STEP = 50;
export const TARGET_MIN = 100;
export const TARGET_MAX = 10000;

export function isValidTarget(target: number): boolean {
    return (
        Number.isInteger(target) &&
        target >= TARGET_MIN &&
        target <= TARGET_MAX &&
        target % TARGET_STEP === 0
    );
}

/** The whole number typed into the custom Target field, or null when the text is not one. */
export function parseCustomTarget(text: string): number | null {
    const trimmed = text.trim();
    return /^\d+$/.test(trimmed) ? Number(trimmed) : null;
}
