import type { ListedPlay } from '@/domain/play.domain.ts';
import type { TranslationKey } from '@/shared/i18n/catalogs/en.ts';
import { INTL_LOCALES, type Locale } from '@/shared/i18n/locale.ts';

/** The Plays of one local calendar day, in the order they came, and that day's local midnight. */
export interface DayGroup {
    day: Date;
    plays: ListedPlay[];
}

/**
 * Groups the Plays by the local calendar day of their last activity. The order of the input is kept, so
 * newest-first stays newest-first.
 */
export function groupByDay(plays: ListedPlay[]): DayGroup[] {
    const groups = new Map<number, DayGroup>();
    for (const play of plays) {
        const day = startOfDay(play.lastActivityAt);
        const group = groups.get(day.getTime());
        if (group) group.plays.push(play);
        else groups.set(day.getTime(), { day, plays: [play] });
    }
    return [...groups.values()];
}

/**
 * The heading of a day: "Today" and "Yesterday" in the app language, otherwise the weekday, day
 * and month, with the year only when it is not the current one.
 */
export function dayLabel(
    day: Date,
    now: Date,
    locale: Locale,
    t: (key: TranslationKey) => string,
): string {
    const today = startOfDay(now);
    if (sameDay(day, today)) return t('plays.today');
    if (sameDay(day, new Date(today.getFullYear(), today.getMonth(), today.getDate() - 1))) {
        return t('plays.yesterday');
    }
    const options: Intl.DateTimeFormatOptions = {
        weekday: 'short',
        day: 'numeric',
        month: 'short',
        ...(day.getFullYear() !== now.getFullYear() ? { year: 'numeric' } : {}),
    };
    return new Intl.DateTimeFormat(INTL_LOCALES[locale], options).format(day);
}

/** Local midnight of the calendar day the instant falls on. */
function startOfDay(instant: Date): Date {
    return new Date(instant.getFullYear(), instant.getMonth(), instant.getDate());
}

function sameDay(a: Date, b: Date): boolean {
    return startOfDay(a).getTime() === startOfDay(b).getTime();
}
