import { Link } from '@tanstack/react-router';

import { useCircles } from '@/features/circles/hooks/circle-queries.hook.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** The Owner's home: the list of Circles, each linking to its home, and the way to add one. */
export function CircleList() {
    const { t } = useI18n();

    return (
        <div className="flex flex-col gap-6">
            <div className="flex flex-wrap items-center justify-between gap-3">
                <h1 className="text-2xl font-semibold">{t('circles.title')}</h1>
                <Link
                    to="/circles/new"
                    className="inline-flex h-11 items-center rounded-md bg-primary px-4 text-sm font-medium text-primary-foreground outline-none hover:bg-primary/90 focus-visible:ring-2 focus-visible:ring-ring"
                >
                    {t('circles.new')}
                </Link>
            </div>
            <CircleListBody />
        </div>
    );
}

/** Loading, failure, empty and the list itself; nothing is claimed as empty before the list arrives. */
function CircleListBody() {
    const { t } = useI18n();
    const circles = useCircles();

    if (circles.isPending) return <p className="text-muted-foreground">{t('common.loading')}</p>;
    if (circles.isError) {
        return (
            <p role="alert" className="text-sm text-destructive">
                {localizedErrorMessage(circles.error, t)}
            </p>
        );
    }
    if (circles.data.length === 0) {
        return <p className="text-sm text-muted-foreground">{t('circles.empty')}</p>;
    }

    return (
        <ul className="flex flex-col divide-y divide-border rounded-md border border-border bg-card">
            {circles.data.map((circle) => (
                <li key={circle.id}>
                    <Link
                        to="/c/$slug"
                        params={{ slug: circle.slug }}
                        className="flex min-h-11 items-center px-4 py-3 font-medium outline-none hover:bg-accent focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-inset"
                    >
                        {circle.name}
                    </Link>
                </li>
            ))}
        </ul>
    );
}
