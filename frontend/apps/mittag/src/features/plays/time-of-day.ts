import { INTL_LOCALES, type Locale } from '@/shared/i18n/locale.ts';

/** The local time of day in the short style of the app language, such as "12:41". */
export function timeOfDay(date: Date, locale: Locale): string {
    return new Intl.DateTimeFormat(INTL_LOCALES[locale], { timeStyle: 'short' }).format(date);
}
