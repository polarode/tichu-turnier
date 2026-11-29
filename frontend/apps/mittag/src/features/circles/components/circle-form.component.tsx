import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate } from '@tanstack/react-router';
import { Button } from '@tichu/ui/button.tsx';
import { useRef } from 'react';
import { useForm, useWatch } from 'react-hook-form';

import { createCircleSchema, type CircleCreateValues } from '@/features/circles/circle-schemas.ts';
import { useCreateCircle } from '@/features/circles/hooks/circle-queries.hook.ts';
import { slugify } from '@/features/circles/slugify.ts';
import { FormAlert } from '@/shared/components/form-alert.component.tsx';
import { FormField } from '@/shared/components/form-field.component.tsx';
import { applyServerError } from '@/shared/forms/server-error.ts';
import { fillPlaceholders } from '@/shared/i18n/fill-placeholders.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** Backend problem fields that belong to an input here; anything else is a form-level message. */
const CREATE_ANCHORS = {
    fields: { name: 'name', slug: 'slug', password: 'password' } as const,
};

/**
 * Create form for an Owner. The address follows the name until the Owner types into it
 * themselves; the address is always lowercase. On success the new Circle's home opens.
 */
export function CircleForm() {
    const { t } = useI18n();
    const navigate = useNavigate();
    const createCircle = useCreateCircle();
    const form = useForm<CircleCreateValues>({
        resolver: zodResolver(createCircleSchema(t)),
        defaultValues: { name: '', slug: '', password: '' },
    });
    const slugEdited = useRef(false);

    const nameField = form.register('name');
    const slugField = form.register('slug');
    const slug = useWatch({ control: form.control, name: 'slug' });

    const onSubmit = form.handleSubmit(async (values) => {
        try {
            const circle = await createCircle.mutateAsync(values);
            await navigate({ to: '/c/$slug', params: { slug: circle.slug } });
        } catch (error) {
            applyServerError(form.setError, error, t, CREATE_ANCHORS);
        }
    });

    const rootError = form.formState.errors.root?.message;

    return (
        <form onSubmit={onSubmit} noValidate className="flex max-w-sm flex-col gap-4">
            <FormAlert message={rootError} />

            <FormField
                {...nameField}
                id="name"
                type="text"
                autoComplete="off"
                label={t('circles.form.name')}
                error={form.formState.errors.name?.message}
                onChange={(event) => {
                    void nameField.onChange(event);
                    if (!slugEdited.current) {
                        form.setValue('slug', slugify(event.target.value));
                    }
                }}
            />

            <div className="flex flex-col gap-1.5">
                <FormField
                    {...slugField}
                    id="slug"
                    type="text"
                    autoComplete="off"
                    autoCapitalize="none"
                    spellCheck={false}
                    label={t('circles.form.slug')}
                    error={form.formState.errors.slug?.message}
                    onChange={(event) => {
                        slugEdited.current = true;
                        event.target.value = event.target.value.toLowerCase();
                        void slugField.onChange(event);
                    }}
                />
                <p className="text-xs text-muted-foreground">
                    {fillPlaceholders(t('circles.form.slugHint'), { slug })}
                </p>
            </div>

            <FormField
                id="password"
                type="password"
                autoComplete="new-password"
                label={t('circles.form.password')}
                error={form.formState.errors.password?.message}
                {...form.register('password')}
            />

            <Button type="submit" size="touch" disabled={createCircle.isPending}>
                {createCircle.isPending ? t('circles.form.pending') : t('circles.form.submit')}
            </Button>
        </form>
    );
}
