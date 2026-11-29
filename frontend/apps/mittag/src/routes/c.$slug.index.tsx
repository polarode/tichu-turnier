import { createFileRoute } from '@tanstack/react-router';

import { CircleHome } from '@/features/circles/components/circle-home.component.tsx';

/** A Circle's home, by its address. Signed-out visitors see the sign-in form in its place. */
function CircleHomeRoute() {
    const { slug } = Route.useParams();
    return <CircleHome slug={slug} />;
}

export const Route = createFileRoute('/c/$slug/')({
    component: CircleHomeRoute,
});
