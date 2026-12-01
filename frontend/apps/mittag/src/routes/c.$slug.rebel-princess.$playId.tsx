import { createFileRoute } from '@tanstack/react-router';

import { RebelPrincessProgressScreen } from '@/features/games/rebel-princess/components/rebel-princess-progress-screen.component.tsx';

/** The progress screen of a Rebel Princess Play, by the Circle's address and the Play's id. */
function RebelPrincessPlayRoute() {
    const { slug, playId } = Route.useParams();
    return <RebelPrincessProgressScreen slug={slug} playId={playId} />;
}

export const Route = createFileRoute('/c/$slug/rebel-princess/$playId')({
    component: RebelPrincessPlayRoute,
});
