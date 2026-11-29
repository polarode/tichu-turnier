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
    'error.invalidCredentials': 'E-Mail oder Passwort ist falsch.',
    'error.tooManyAttempts':
        'Zu viele fehlgeschlagene Anmeldeversuche. Bitte in ein paar Minuten erneut versuchen.',
    'error.unauthenticated': 'Bitte anmelden, um fortzufahren.',
    'error.forbidden': 'Du hast keine Berechtigung für diese Aktion.',

    'login.title': 'Anmelden',
    'login.submit': 'Anmelden',
    'login.pending': 'Anmeldung läuft…',
    'login.hint': 'Am Tisch? Öffne den Link deiner Gruppe.',

    'auth.email': 'E-Mail',
    'auth.password': 'Passwort',
    'auth.menu': 'Konto',
    'auth.signedInAs': 'Angemeldet als',
    'auth.logout': 'Abmelden',
    'auth.logout.pending': 'Abmeldung läuft…',

    'validation.email.required': 'E-Mail ist erforderlich.',
    'validation.email.invalid': 'Bitte eine gültige E-Mail-Adresse eingeben.',
    'validation.password.required': 'Passwort ist erforderlich.',

    'circles.title': 'Gruppen',
    'circles.empty': 'Noch keine Gruppen.',
};
