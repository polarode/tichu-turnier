import { Link } from '@tanstack/react-router';

import { isNotFound } from '@/shared/api/api-error.ts';
import { CircleNotFound } from '@/features/circles/components/circle-not-found.component.tsx';
import { LoginScreen } from '@/features/auth/components/login-screen.component.tsx';
import { useSession } from '@/features/auth/hooks/auth-queries.hook.ts';
import { canManageCircle } from '@/domain/circle.domain.ts';
import { useCircle } from '@/features/circles/hooks/circle-queries.hook.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * A Circle's home. Without a session the sign-in form stands in for it; the Circle's own
 * Shared Login form belongs here later. An unknown slug shows "Circle not found".
 */
export function CircleHome({ slug }: { slug: string }) {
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
    // Stays on the Circle page after sign-in: the session update renders the home in its place.
    if (!session.data) return <LoginScreen showHint={false} redirectTo={null} />;

    return <CircleHomeBody slug={slug} />;
}

function CircleHomeBody({ slug }: { slug: string }) {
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

    const view = circle.data;

    return (
        <section className="flex flex-col gap-6">
            <div className="flex flex-wrap items-center justify-between gap-3">
                <h1 className="text-2xl font-semibold">{view.name}</h1>
                {canManageCircle(view) ? (
                    <Link
                        to="/c/$slug/settings"
                        params={{ slug: view.slug }}
                        className="inline-flex h-11 items-center rounded-md border border-input bg-card px-4 text-sm font-medium outline-none hover:bg-accent focus-visible:ring-2 focus-visible:ring-ring"
                    >
                        {t('circles.settings.link')}
                    </Link>
                ) : null}
            </div>
            <p className="text-sm text-muted-foreground">{t('circles.home.empty')}</p>
        </section>
    );
}
