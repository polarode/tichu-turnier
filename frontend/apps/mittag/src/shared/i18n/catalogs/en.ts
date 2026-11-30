import { rulesEn } from '@tichu/rules/catalogs/en.ts';

/**
 * English catalog. This file is the source of truth for translation keys:
 * `TranslationKey` is derived from it, and every other catalog must cover the
 * exact same keys. `catalog.spec.ts` fails CI if a key is missing from any
 * catalog, or maps to an empty string.
 */
export const en = {
    ...rulesEn,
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
    'error.slugTaken': 'This address is already taken.',
    'error.playerNameTaken': 'This name is already taken.',
    'error.invalidLineUp':
        "This line-up isn't allowed: check for a Player seated twice or a Guest named like a Player.",
    'error.gameInvalid': 'These scores break a Tichu rule.',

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

    'common.loading': 'Loading…',
    'common.retry': 'Try again',
    'common.notifications': 'Notifications',

    'circles.title': 'Circles',
    'circles.empty': 'No Circles yet.',
    'circles.new': 'New Circle',
    'circles.home.empty': 'Nothing recorded yet.',
    'circles.home.newGame': 'New Game',
    'circles.settings.link': 'Settings',
    'circles.settings.title': 'Settings',
    'circles.settings.rename': 'Rename',
    'circles.settings.saved': 'Saved.',
    'circles.settings.back': 'Back to the Circle',
    'circles.settings.sharedLogin': 'Shared Login',
    'circles.settings.setPassword': 'Set new password',
    'circles.settings.showPassword': 'Show password',
    'circles.settings.hidePassword': 'Hide password',
    'circles.login.title': 'Open this Circle',
    'circles.login.intro': "Enter the Circle's password to continue.",
    'circles.login.submit': 'Open',
    'circles.login.pending': 'Opening…',
    'circles.login.accountLink': 'Sign in with your account',
    'circles.login.wrongPassword': 'Wrong password.',
    'circles.login.showPassword': 'Show password',
    'circles.login.hidePassword': 'Hide password',
    'circles.menu': 'Circle menu',
    'circles.leave': 'Leave Circle',
    'circles.notFound': 'Circle not found',
    'circles.backToList': 'Back to Circles',
    'circles.form.name': 'Name',
    'circles.form.slug': 'Address',
    'circles.form.slugHint': 'Reachable at /c/{slug}',
    'circles.form.password': 'Password',
    'circles.form.submit': 'Create',
    'circles.form.pending': 'Creating…',
    'tichu.newGame.title': 'New Game',
    'tichu.newGame.team': 'Team {n}',
    'tichu.newGame.teamNames': '{first} & {second}',
    'tichu.newGame.saved': 'Game saved',
    'tichu.newGame.continue': 'Continue',
    'tichu.newGame.back': 'Back to line-up',
    'tichu.newGame.emptySeat': 'Pick a player',
    'tichu.newGame.rematch': 'Rematch',
    'plays.today': 'Today',
    'plays.yesterday': 'Yesterday',
    'plays.separator': ' · ',
    'tichu.play.teamScore': '{names} {score}',
    'circles.home.newMatch': 'New Match',
    'circles.home.comingSoon': 'Coming soon',
    'circles.home.recent': 'Recent',
    'tichu.play.teamsVersus': '{team1} · {team2}',
    'tichu.newGame.save': 'Save game',
    'games.tichu.name': 'Tichu',
    'players.sheet.seatTitle': 'Team {team} · Seat {seat}',
    'players.sheet.search': 'Search',
    'players.sheet.empty': 'No Players match.',
    'players.sheet.clear': 'Clear seat',
    'players.sheet.close': 'Close',
    'players.sheet.newPlayer': 'New Player "{name}"',
    'players.sheet.guest': 'Guest "{name}"',
    'players.sheet.nameTaken': 'This name is taken. Add an initial, e.g. "{name} K."',
    'players.guestLabel': 'Guest',
    'validation.circle.name.required': 'Name is required.',
    'validation.circle.name.tooLong': 'The name can be at most 80 characters long.',
    'validation.circle.slug.invalid': 'Use 3 to 40 lowercase letters, digits or dashes.',
    'validation.circle.password.tooShort': 'The password needs at least 8 characters.',
    'validation.circle.password.tooLong':
        'The password is too long: at most 72 characters, and umlauts count twice.',
};

/** Union of every user-facing string the app can render. */
export type TranslationKey = keyof typeof en;

/** A complete catalog: every translation key mapped to a string. */
export type Catalog = Record<TranslationKey, string>;
