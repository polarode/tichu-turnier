/**
 * English catalog. This file is the source of truth for translation keys:
 * `TranslationKey` is derived from it, and every other catalog must cover the
 * exact same keys. `catalog.spec.ts` fails CI if a key is missing from any
 * catalog, or maps to an empty string.
 */
export const en = {
    'app.name': 'Card Crew',

    'theme.label': 'Colour scheme',
    'theme.light': 'Light',
    'theme.dark': 'Dark',
    'theme.system': 'System',
    'language.label': 'Language',
    'language.de': 'German',
    'language.en': 'English',

    'error.unknown': 'Something went wrong. Please try again.',
    'error.notFound': 'Not found.',
    'error.invalidInput': 'Please check your input.',
    'error.invalidCredentials': 'Email or password is incorrect.',
    'error.tooManyAttempts': 'Too many failed sign-in attempts. Please try again in a few minutes.',
    'error.unauthenticated': 'Please sign in to continue.',
    'error.forbidden': 'You do not have permission to do that.',

    'login.title': 'Sign in',
    'login.submit': 'Sign in',
    'login.pending': 'Signing in…',
    'login.hint': "At the table? Open your Circle's link.",

    'auth.email': 'Email',
    'auth.password': 'Password',
    'auth.menu': 'Account',
    'auth.signedInAs': 'Signed in as',
    'auth.logout': 'Log out',
    'auth.logout.pending': 'Logging out…',

    'validation.email.required': 'Email is required.',
    'validation.email.invalid': 'Enter a valid email address.',
    'validation.password.required': 'Password is required.',

    'circles.title': 'Circles',
    'circles.empty': 'No Circles yet.',
};

/** Union of every user-facing string the app can render. */
export type TranslationKey = keyof typeof en;

/** A complete catalog: every translation key mapped to a string. */
export type Catalog = Record<TranslationKey, string>;
