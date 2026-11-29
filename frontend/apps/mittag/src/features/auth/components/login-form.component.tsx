import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate } from '@tanstack/react-router';
import { Button } from '@tichu/ui/button.tsx';
import { useForm } from 'react-hook-form';

import { createLoginSchema, type LoginValues } from '@/features/auth/auth-schemas.ts';
import { useLogin } from '@/features/auth/hooks/auth-queries.hook.ts';
import { FormAlert } from '@/shared/components/form-alert.component.tsx';
import { FormField } from '@/shared/components/form-field.component.tsx';
import { applyServerError } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

interface LoginFormProps {
    /** Where a successful sign-in goes; `null` stays on the current page (the Circle home reacts to the new session). */
    redirectTo?: '/' | null;
}

/** Sign-in form: client-side validation, localized server errors, and on success back to `redirectTo`. */
export function LoginForm({ redirectTo = '/' }: LoginFormProps) {
    const { t } = useI18n();
    const navigate = useNavigate();
    const login = useLogin();
    const form = useForm<LoginValues>({ resolver: zodResolver(createLoginSchema(t)) });

    const onSubmit = form.handleSubmit(async (values) => {
        try {
            await login.mutateAsync(values);
            if (redirectTo !== null) await navigate({ to: redirectTo });
        } catch (error) {
            applyServerError(form.setError, error, t);
        }
    });

    const rootError = form.formState.errors.root?.message;

    return (
        <form onSubmit={onSubmit} noValidate className="flex max-w-sm flex-col gap-4">
            <FormAlert message={rootError} />

            <FormField
                id="email"
                type="email"
                autoComplete="email"
                label={t('auth.email')}
                error={form.formState.errors.email?.message}
                {...form.register('email')}
            />
            <FormField
                id="password"
                type="password"
                autoComplete="current-password"
                label={t('auth.password')}
                error={form.formState.errors.password?.message}
                {...form.register('password')}
            />

            <Button type="submit" disabled={login.isPending}>
                {login.isPending ? t('login.pending') : t('login.submit')}
            </Button>
        </form>
    );
}
