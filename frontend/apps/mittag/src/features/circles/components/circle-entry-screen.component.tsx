import { CircleEntryForm } from '@/features/circles/components/circle-entry-form.component.tsx';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * The start page for anyone without an account: the way into a Circle and nothing else.
 * Signing in to an account happens in the header's sign-in icon, on every page.
 */
export function CircleEntryScreen() {
    const { t } = useI18n();

    return (
        <section className="flex flex-col gap-6">
            <h1 className="text-2xl font-semibold">{t('circles.entry.title')}</h1>
            <CircleEntryForm />
        </section>
    );
}
