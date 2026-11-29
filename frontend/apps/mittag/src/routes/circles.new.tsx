import { createFileRoute, redirect } from '@tanstack/react-router';

import { CircleForm } from '@/features/circles/components/circle-form.component.tsx';
import { sessionQueryOptions } from '@/features/auth/hooks/auth-queries.hook.ts';
import { isOwner } from '@/domain/account.domain.ts';
import { useI18n } from '@/shared/i18n/i18n.context.tsx';

/** The create form for a new Circle. Only the Owner gets it; everyone else goes to the home page. */
function NewCircleRoute() {
    const { t } = useI18n();

    return (
        <div className="flex flex-col gap-6">
            <h1 className="text-2xl font-semibold">{t('circles.new')}</h1>
            <CircleForm />
        </div>
    );
}

export const Route = createFileRoute('/circles/new')({
    // Resolve the session before rendering; a non-Owner is sent to the home page, which shows the login.
    beforeLoad: async ({ context }) => {
        const account = await context.queryClient.ensureQueryData(sessionQueryOptions);
        if (!isOwner(account)) {
            throw redirect({ to: '/' });
        }
    },
    component: NewCircleRoute,
});
