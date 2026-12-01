import { createFileRoute } from '@tanstack/react-router';

import { MatchLineUp } from '@/features/games/tichu/components/match-line-up.component.tsx';

/** The line-up of a Tichu Match's next Game, by the Circle's address and the Match's Play id. */
function TichuMatchLineUpRoute() {
    const { slug, playId } = Route.useParams();
    return <MatchLineUp slug={slug} playId={playId} />;
}

export const Route = createFileRoute('/c/$slug/tichu/match/$playId_/line-up')({
    component: TichuMatchLineUpRoute,
});
