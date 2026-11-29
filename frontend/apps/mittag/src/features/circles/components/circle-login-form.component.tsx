import { zodResolver } from '@hookform/resolvers/zod';
import { Link } from '@tanstack/react-router';
import { Button } from '@tichu/ui/button.tsx';
import { Eye, EyeOff } from 'lucide-react';
import { useState } from 'react';
import { useForm } from 'react-hook-form';

import { ApiError } from '@/shared/api/api-error.ts';
import {
    createCircleLoginSchema,
    type CircleLoginValues,
} from '@/features/circles/circle-schemas.ts';
import { useCircleLogin } from '@/features/circles/hooks/circle-queries.hook.ts';
import { FormAlert } from '@/shared/components/form-alert.component.tsx';
import { FormField } from '@/shared/components/form-field.component.tsx';
import { applyServerError } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The Circle's own password form, shown in place of its home to a visitor without access.
 * A right password replaces the Circle's query, so the home renders in this same spot.
 */
export function CircleLoginForm({ slug }: { slug: string }) {
    const { t } = useI18n();
    const login = useCircleLogin(slug);
    const [revealed, setRevealed] = useState(false);
    const form = useForm<CircleLoginValues>({
        resolver: zodResolver(createCircleLoginSchema(t)),
        defaultValues: { password: '' },
    });

    const onSubmit = form.handleSubmit(async ({ password }) => {
        try {
            await login.mutateAsync(password);
        } catch (error) {
            // The Circle says "wrong password" in its own words, not the account's email/password text.
            if (error instanceof ApiError && error.code === 'INVALID_CREDENTIALS') {
                form.setError('root', {
                    type: 'server',
                    message: t('circles.login.wrongPassword'),
                });
            } else {
                applyServerError(form.setError, error, t);
            }
        }
    });

    const rootError = form.formState.errors.root?.message;

    return (
        <section className="flex max-w-sm flex-col gap-6">
            <div className="flex flex-col gap-2">
                <h1 className="text-2xl font-semibold">{t('circles.login.title')}</h1>
                <p className="text-sm text-muted-foreground">{t('circles.login.intro')}</p>
            </div>
            <form onSubmit={onSubmit} noValidate className="flex flex-col gap-4">
                <FormAlert message={rootError} />
                <FormField
                    id="password"
                    type={revealed ? 'text' : 'password'}
                    autoComplete="current-password"
                    label={t('circles.form.password')}
                    error={form.formState.errors.password?.message}
                    {...form.register('password')}
                />
                <div className="flex flex-wrap items-center gap-3">
                    <Button type="submit" size="touch" disabled={login.isPending}>
                        {login.isPending ? t('circles.login.pending') : t('circles.login.submit')}
                    </Button>
                    <Button
                        type="button"
                        variant="ghost"
                        size="touch"
                        onClick={() => setRevealed((value) => !value)}
                    >
                        {revealed ? (
                            <EyeOff aria-hidden="true" className="size-4" />
                        ) : (
                            <Eye aria-hidden="true" className="size-4" />
                        )}
                        {revealed
                            ? t('circles.login.hidePassword')
                            : t('circles.login.showPassword')}
                    </Button>
                </div>
            </form>
            <Link
                to="/login"
                className="text-sm font-medium text-primary underline-offset-4 hover:underline"
            >
                {t('circles.login.accountLink')}
            </Link>
        </section>
    );
}
