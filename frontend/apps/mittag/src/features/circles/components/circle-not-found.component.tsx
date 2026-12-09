import { Link } from '@tanstack/react-router';

import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** Shown for a short name no Circle answers to, with a way back to the Owner's list. */
export function CircleNotFound() {
    const { t } = useI18n();

    return (
        <div className="flex flex-col gap-4">
            <p role="alert" className="text-destructive">
                {t('circles.notFound')}
            </p>
            <Link
                to="/"
                className="text-sm font-medium text-primary underline-offset-4 hover:underline"
            >
                {t('circles.backToList')}
            </Link>
        </div>
    );
}
