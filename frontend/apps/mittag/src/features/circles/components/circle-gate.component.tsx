import type { ReactNode } from 'react';

import { isNotFound, isUnauthenticated } from '@/shared/api/api-error.ts';
import { CircleLoginForm } from '@/features/circles/components/circle-login-form.component.tsx';
import { CircleNotFound } from '@/features/circles/components/circle-not-found.component.tsx';
import type { CircleView } from '@/domain/circle.domain.ts';
import { useCircle } from '@/features/circles/hooks/circle-queries.hook.ts';
import { localizedErrorMessage } from '@/shared/forms/server-error.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/**
 * Gates a page of one Circle. The Circle's own answer decides what shows: the page, given the
 * Circle's view, when the caller has access (an Account or the Shared Login); its password form
 * when they do not. An unknown slug shows "Circle not found".
 */
export function CircleGate({
    slug,
    children,
}: {
    slug: string;
    children: (view: CircleView) => ReactNode;
}) {
    const { t } = useI18n();
    const circle = useCircle(slug);

    if (circle.isPending) return <p className="text-muted-foreground">{t('common.loading')}</p>;
    if (circle.isError) {
        if (isNotFound(circle.error)) return <CircleNotFound />;
        if (isUnauthenticated(circle.error)) return <CircleLoginForm slug={slug} />;
        return (
            <p role="alert" className="text-sm text-destructive">
                {localizedErrorMessage(circle.error, t)}
            </p>
        );
    }

    return <>{children(circle.data)}</>;
}
