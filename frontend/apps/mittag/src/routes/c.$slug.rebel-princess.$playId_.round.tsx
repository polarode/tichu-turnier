import { createFileRoute } from '@tanstack/react-router';

import { RoundEntry } from '@/features/games/rebel-princess/components/round-entry.component.tsx';

/** The entry of the next Round of a Rebel Princess Play, by the Circle's address and the Play's id. */
function RebelPrincessRoundRoute() {
    const { slug, playId } = Route.useParams();
    return <RoundEntry slug={slug} playId={playId} />;
}

export const Route = createFileRoute('/c/$slug/rebel-princess/$playId_/round')({
    component: RebelPrincessRoundRoute,
});
