/** Longest slug the server accepts (`3–40 characters`). */
const MAX_SLUG_LENGTH = 40;

const UMLAUTS: Record<string, string> = {
    ä: 'ae',
    ö: 'oe',
    ü: 'ue',
    ß: 'ss',
};

/**
 * Suggests a Circle slug from a name: lowercase `a-z`, `0-9` and single dashes, at most
 * 40 characters. German umlauts are spelled out (ä→ae), other diacritics are stripped.
 * Pure; the form uses it to prefill the slug field, the server still validates it.
 */
export function slugify(name: string): string {
    return name
        .normalize('NFC')
        .toLowerCase()
        .replace(/[äöüß]/g, (char) => UMLAUTS[char] ?? char)
        .normalize('NFD')
        .replace(/\p{M}/gu, '')
        .replace(/[^a-z0-9]+/g, '-')
        .replace(/^-+|-+$/g, '')
        .slice(0, MAX_SLUG_LENGTH)
        .replace(/-+$/, '');
}
