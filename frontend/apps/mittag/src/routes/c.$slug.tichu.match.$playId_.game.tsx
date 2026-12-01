import { createFileRoute } from '@tanstack/react-router';

import { MatchGame } from '@/features/games/tichu/components/match-game.component.tsx';

/** The next Game of a Tichu Match: its line-up and score grid, by the Circle's address and the Match's Play id. */
function TichuMatchGameRoute() {
    const { slug, playId } = Route.useParams();
    return <MatchGame slug={slug} playId={playId} />;
}

export const Route = createFileRoute('/c/$slug/tichu/match/$playId_/game')({
    component: TichuMatchGameRoute,
});
