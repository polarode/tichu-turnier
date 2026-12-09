import { z } from 'zod';

import type { I18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * Circle form schemas, built per locale so their messages are localized. They mirror the
 * backend rules (name length, address shape, password length) without becoming the source
 * of truth: the server still validates every submission.
 */
function nameRule(t: I18n['t']) {
    return z
        .string()
        .trim()
        .min(1, t('validation.circle.name.required'))
        .max(80, t('validation.circle.name.tooLong'));
}

/**
 * The Circle's address: what the server accepts as a slug. Both the create form and the
 * login screen's address form use it, so the two cannot drift apart.
 */
function slugRule(t: I18n['t']) {
    return z
        .string()
        .trim()
        .min(1, t('validation.circle.slug.required'))
        .regex(/^[a-z0-9-]{3,40}$/, t('validation.circle.slug.invalid'));
}

function passwordRule(t: I18n['t']) {
    return (
        z
            .string()
            .min(8, t('validation.circle.password.tooShort'))
            .max(72, t('validation.circle.password.tooLong'))
            // bcrypt reads at most 72 bytes, so the server also caps the UTF-8 length: an umlaut counts twice.
            .refine(
                (value) => new TextEncoder().encode(value).length <= 72,
                t('validation.circle.password.tooLong'),
            )
    );
}

/** The create form: name, address and the Shared Login password. */
export function createCircleSchema(t: I18n['t']) {
    return z.object({
        name: nameRule(t),
        slug: slugRule(t),
        password: passwordRule(t),
    });
}

export type CircleCreateValues = z.infer<ReturnType<typeof createCircleSchema>>;

/**
 * The address form on the login screen: the address of the Circle to open. Same rule as the
 * create form, so a typo stops here instead of ending on "Circle not found".
 */
export function createCircleEntrySchema(t: I18n['t']) {
    return z.object({ slug: slugRule(t) });
}

export type CircleEntryValues = z.infer<ReturnType<typeof createCircleEntrySchema>>;

/** The rename form on the settings page. */
export function createRenameSchema(t: I18n['t']) {
    return z.object({ name: nameRule(t) });
}

export type RenameValues = z.infer<ReturnType<typeof createRenameSchema>>;

/** The Circle's password form on its page. Only presence is checked: the server judges the password. */
export function createCircleLoginSchema(t: I18n['t']) {
    return z.object({ password: z.string().min(1, t('validation.password.required')) });
}

export type CircleLoginValues = z.infer<ReturnType<typeof createCircleLoginSchema>>;

/** The Shared Login password form on the settings page. */
export function createSharedLoginSchema(t: I18n['t']) {
    return z.object({ password: passwordRule(t) });
}

export type SharedLoginValues = z.infer<ReturnType<typeof createSharedLoginSchema>>;
