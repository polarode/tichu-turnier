import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate } from '@tanstack/react-router';
import { Button } from '@tichu/ui/button.tsx';
import { useForm } from 'react-hook-form';

import {
    createCircleEntrySchema,
    type CircleEntryValues,
} from '@/features/circles/circle-schemas.ts';
import { FormField } from '@/shared/components/form-field.component.tsx';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The way into a Circle without an Account: type the Circle's address and land on its page,
 * which asks for the Shared Login password. Like the create form, the address is lowercase.
 */
export function CircleEntryForm() {
    const { t } = useI18n();
    const navigate = useNavigate();
    const form = useForm<CircleEntryValues>({
        resolver: zodResolver(createCircleEntrySchema(t)),
        defaultValues: { slug: '' },
    });

    const onSubmit = form.handleSubmit(async ({ slug }) => {
        await navigate({ to: '/c/$slug', params: { slug } });
    });

    const slugField = form.register('slug');

    return (
        <form onSubmit={onSubmit} noValidate className="flex max-w-sm flex-col gap-4">
            <p className="text-sm text-muted-foreground">{t('circles.entry.intro')}</p>
            <FormField
                {...slugField}
                id="circle-address"
                type="text"
                autoComplete="off"
                autoCapitalize="none"
                spellCheck={false}
                label={t('circles.form.slug')}
                error={form.formState.errors.slug?.message}
                onChange={(event) => {
                    event.target.value = event.target.value.toLowerCase();
                    void slugField.onChange(event);
                }}
            />
            <Button type="submit" size="touch">
                {t('circles.login.submit')}
            </Button>
        </form>
    );
}
