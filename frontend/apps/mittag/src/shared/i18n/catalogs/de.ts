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
    'error.slugTaken': 'Diese Adresse ist schon vergeben.',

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

    'common.loading': 'Lädt…',

    'circles.title': 'Gruppen',
    'circles.empty': 'Noch keine Gruppen.',
    'circles.new': 'Neue Gruppe',
    'circles.home.empty': 'Noch nichts eingetragen.',
    'circles.settings.link': 'Einstellungen',
    'circles.settings.title': 'Einstellungen',
    'circles.settings.rename': 'Umbenennen',
    'circles.settings.saved': 'Gespeichert.',
    'circles.settings.back': 'Zurück zur Gruppe',
    'circles.settings.sharedLogin': 'Gemeinsamer Login',
    'circles.settings.setPassword': 'Neues Passwort setzen',
    'circles.settings.showPassword': 'Passwort anzeigen',
    'circles.settings.hidePassword': 'Passwort verbergen',
    'circles.notFound': 'Gruppe nicht gefunden',
    'circles.backToList': 'Zur Gruppenübersicht',
    'circles.form.name': 'Name',
    'circles.form.slug': 'Adresse',
    'circles.form.slugHint': 'Erreichbar unter /c/{slug}',
    'circles.form.password': 'Passwort',
    'circles.form.submit': 'Erstellen',
    'circles.form.pending': 'Wird erstellt…',
    'validation.circle.name.required': 'Name ist erforderlich.',
    'validation.circle.name.tooLong': 'Der Name darf höchstens 80 Zeichen lang sein.',
    'validation.circle.slug.invalid':
        'Bitte 3 bis 40 Zeichen: Kleinbuchstaben, Ziffern oder Bindestriche.',
    'validation.circle.password.tooShort': 'Das Passwort braucht mindestens 8 Zeichen.',
    'validation.circle.password.tooLong':
        'Das Passwort ist zu lang: höchstens 72 Zeichen, Umlaute zählen doppelt.',
};
