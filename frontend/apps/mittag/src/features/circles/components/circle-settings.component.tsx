import { zodResolver } from '@hookform/resolvers/zod';
import { Link, Navigate } from '@tanstack/react-router';
import { Button } from '@tichu/ui/button.tsx';
import { Eye, EyeOff } from 'lucide-react';
import { useState } from 'react';
import { useForm } from 'react-hook-form';

import { useSession } from '@/features/auth/hooks/auth-queries.hook.ts';
import { canManageCircle, type CircleView } from '@/domain/circle.domain.ts';
import { CircleNotFound } from '@/features/circles/components/circle-not-found.component.tsx';
import {
    createRenameSchema,
    createSharedLoginSchema,
    type RenameValues,
    type SharedLoginValues,
} from '@/features/circles/circle-schemas.ts';
import {
    useCircle,
    useRenameCircle,
    useSetSharedLoginPassword,
} from '@/features/circles/hooks/circle-queries.hook.ts';
import { FormAlert } from '@/shared/components/form-alert.component.tsx';
import { FormField } from '@/shared/components/form-field.component.tsx';
import { isNotFound } from '@/shared/api/api-error.ts';
import { applyServerError, localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * Settings for one Circle: rename and the Shared Login password. Only the Owner and Circle
 * Admins get them; everyone else is sent back to the Circle's home.
 */
export function CircleSettings({ slug }: { slug: string }) {
    const { t } = useI18n();
    const session = useSession();

    if (session.isPending) return <p className="text-muted-foreground">{t('common.loading')}</p>;
    if (session.isError) {
        return (
            <p role="alert" className="text-sm text-destructive">
                {localizedErrorMessage(session.error, t)}
            </p>
        );
    }
    if (!session.data) return <Navigate to="/c/$slug" params={{ slug }} replace />;

    return <CircleSettingsBody slug={slug} />;
}

function CircleSettingsBody({ slug }: { slug: string }) {
    const { t } = useI18n();
    const circle = useCircle(slug);

    if (circle.isPending) return <p className="text-muted-foreground">{t('common.loading')}</p>;
    if (circle.isError) {
        if (isNotFound(circle.error)) return <CircleNotFound />;
        return (
            <p role="alert" className="text-sm text-destructive">
                {localizedErrorMessage(circle.error, t)}
            </p>
        );
    }
    if (!canManageCircle(circle.data)) {
        return <Navigate to="/c/$slug" params={{ slug }} replace />;
    }

    return <SettingsPage circle={circle.data} />;
}

function SettingsPage({ circle }: { circle: CircleView }) {
    const { t } = useI18n();

    return (
        <section className="flex flex-col gap-8">
            <Link
                to="/c/$slug"
                params={{ slug: circle.slug }}
                className="text-sm font-medium text-primary underline-offset-4 hover:underline"
            >
                {t('circles.settings.back')}
            </Link>
            <h1 className="text-2xl font-semibold">{t('circles.settings.title')}</h1>
            <RenameForm circle={circle} />
            <SharedLoginForm slug={circle.slug} />
        </section>
    );
}

function RenameForm({ circle }: { circle: CircleView }) {
    const { t } = useI18n();
    const rename = useRenameCircle();
    const [saved, setSaved] = useState(false);
    const form = useForm<RenameValues>({
        resolver: zodResolver(createRenameSchema(t)),
        defaultValues: { name: circle.name },
    });

    const onSubmit = form.handleSubmit(async ({ name }) => {
        setSaved(false);
        try {
            const updated = await rename.mutateAsync({ slug: circle.slug, name });
            form.reset({ name: updated.name });
            setSaved(true);
        } catch (error) {
            applyServerError(form.setError, error, t, { fields: { name: 'name' } });
        }
    });

    const rootError = form.formState.errors.root?.message;

    return (
        <form onSubmit={onSubmit} noValidate className="flex max-w-sm flex-col gap-4">
            <FormAlert message={rootError} />
            <FormField
                id="name"
                type="text"
                autoComplete="off"
                label={t('circles.form.name')}
                error={form.formState.errors.name?.message}
                {...form.register('name')}
            />
            <div className="flex flex-wrap items-center gap-3">
                <Button type="submit" size="touch" disabled={rename.isPending}>
                    {t('circles.settings.rename')}
                </Button>
                {saved ? (
                    <p role="status" className="text-sm text-muted-foreground">
                        {t('circles.settings.saved')}
                    </p>
                ) : null}
            </div>
        </form>
    );
}

function SharedLoginForm({ slug }: { slug: string }) {
    const { t } = useI18n();
    const setPassword = useSetSharedLoginPassword();
    const [saved, setSaved] = useState(false);
    const [revealed, setRevealed] = useState(false);
    const form = useForm<SharedLoginValues>({
        resolver: zodResolver(createSharedLoginSchema(t)),
        defaultValues: { password: '' },
    });

    const onSubmit = form.handleSubmit(async ({ password }) => {
        setSaved(false);
        try {
            await setPassword.mutateAsync({ slug, password });
            form.reset({ password: '' });
            setSaved(true);
        } catch (error) {
            applyServerError(form.setError, error, t, { fields: { password: 'password' } });
        }
    });

    const rootError = form.formState.errors.root?.message;

    return (
        <section className="flex flex-col gap-4">
            <h2 className="text-lg font-semibold">{t('circles.settings.sharedLogin')}</h2>
            <form onSubmit={onSubmit} noValidate className="flex max-w-sm flex-col gap-4">
                <FormAlert message={rootError} />
                <FormField
                    id="password"
                    type={revealed ? 'text' : 'password'}
                    autoComplete="new-password"
                    label={t('circles.form.password')}
                    error={form.formState.errors.password?.message}
                    {...form.register('password')}
                />
                <div className="flex flex-wrap items-center gap-3">
                    <Button type="submit" size="touch" disabled={setPassword.isPending}>
                        {t('circles.settings.setPassword')}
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
                            ? t('circles.settings.hidePassword')
                            : t('circles.settings.showPassword')}
                    </Button>
                    {saved ? (
                        <p role="status" className="text-sm text-muted-foreground">
                            {t('circles.settings.saved')}
                        </p>
                    ) : null}
                </div>
            </form>
        </section>
    );
}
