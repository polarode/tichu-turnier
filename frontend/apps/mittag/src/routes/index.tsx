import { createFileRoute } from '@tanstack/react-router';

import { sessionQueryOptions, useSession } from '@/features/auth/hooks/auth-queries.hook.ts';
import { CircleEntryScreen } from '@/features/circles/components/circle-entry-screen.component.tsx';
import { CircleList } from '@/features/circles/components/circle-list.component.tsx';
import { isOwner } from '@/domain/account.domain.ts';

/** The Owner sees the Circle list; everyone else gets the way into a Circle. */
function HomeRoute() {
    const { data: account } = useSession();

    if (isOwner(account)) return <CircleList />;
    return <CircleEntryScreen />;
}

export const Route = createFileRoute('/')({
    // Resolve the session before rendering so the first paint already knows who is signed in.
    beforeLoad: async ({ context }) => {
        await context.queryClient.ensureQueryData(sessionQueryOptions);
    },
    component: HomeRoute,
});
