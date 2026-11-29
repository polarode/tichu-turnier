import { createFileRoute } from '@tanstack/react-router';

import { CircleSettings } from '@/features/circles/components/circle-settings.component.tsx';

/** A Circle's settings, by its address. Only the Owner and Circle Admins see the forms. */
function CircleSettingsRoute() {
    const { slug } = Route.useParams();
    return <CircleSettings slug={slug} />;
}

export const Route = createFileRoute('/c/$slug/settings')({
    component: CircleSettingsRoute,
});
