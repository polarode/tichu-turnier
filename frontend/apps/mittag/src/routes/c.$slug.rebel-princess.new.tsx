import { createFileRoute } from '@tanstack/react-router';

import { NewRebelPrincessPlay } from '@/features/games/rebel-princess/components/new-rebel-princess-play.component.tsx';

/** The New Rebel Princess Play screen of a Circle, by the Circle's address. */
function NewRebelPrincessPlayRoute() {
    const { slug } = Route.useParams();
    return <NewRebelPrincessPlay slug={slug} />;
}

export const Route = createFileRoute('/c/$slug/rebel-princess/new')({
    component: NewRebelPrincessPlayRoute,
});
