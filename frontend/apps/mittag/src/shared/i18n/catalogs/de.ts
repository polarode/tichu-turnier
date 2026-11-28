import type { Catalog } from './en.ts';

/** German catalog. Typed as `Catalog`, so a missing or unknown key is a compile error. */
export const de: Catalog = {
    'app.name': 'Kartenrunde',

    'theme.label': 'Farbschema',
    'theme.light': 'Hell',
    'theme.dark': 'Dunkel',
    'theme.system': 'System',
    'language.label': 'Sprache',
    'language.de': 'Deutsch',
    'language.en': 'Englisch',

    'error.unknown': 'Etwas ist schiefgelaufen. Bitte erneut versuchen.',
    'error.notFound': 'Nicht gefunden.',
    'error.invalidInput': 'Bitte die Eingaben prüfen.',
    'error.unauthenticated': 'Bitte anmelden, um fortzufahren.',
    'error.forbidden': 'Du hast keine Berechtigung für diese Aktion.',
};
