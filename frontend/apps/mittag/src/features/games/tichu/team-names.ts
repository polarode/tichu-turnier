import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import type { I18n } from '@/shared/i18n/i18n.context.tsx';

/** A team's name from its two Players' names, as the catalog joins them: "Anna & Bernd". */
export function teamNames(t: I18n['t'], first: string, second: string): string {
    return fillPlaceholders(t('tichu.newGame.teamNames'), { first, second });
}
